package com.nexus.expo.data

import android.app.*
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.*
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.RegistrationStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Singleton
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val CHANNEL = "session_reminders"

/** Maintains unique notifications for confirmed seats, using real expo-local start times. */
@Singleton
internal class SessionReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context, private val venue: VenueRepository,
    private val settings: VisitorSettings, private val db: NexusDatabase,
) {
    private val work get() = WorkManager.getInstance(context)
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val lock = Mutex()

    suspend fun cancelAll() = lock.withLock {
        work.cancelAllWorkByTag(CHANNEL).await()
        notifications.activeNotifications.filter { it.notification.channelId == CHANNEL }.forEach {
            notifications.cancel(it.tag, it.id)
        }
    }

    suspend fun cancel(owner: String, id: String) = lock.withLock { remove(owner, id) }

    private suspend fun remove(owner: String, id: String) {
        work.cancelUniqueWork("$CHANNEL/$owner/$id").await()
        notifications.cancel("$CHANNEL/$owner/$id", 0)
        notifications.cancel(id, 0) // Notifications posted by v1.
    }

    suspend fun reconcile(owner: String, before: List<Seat>, after: List<Seat>, clockChanged: Boolean = false) {
        for (id in (before + after).map { it.sessionId }.distinct()) schedule(owner, id, clockChanged)
    }

    suspend fun schedule(owner: String, id: String, clockChanged: Boolean = false) = lock.withLock {
        val account = db.visitor().account()?.takeIf { it.owner == owner } ?: return@withLock
        val seat = db.visitor().seat(id)
        val prefs = settings.persisted.first()
        if (seat?.status != RegistrationStatus.REGISTERED.wire || !prefs.remindersEnabled) {
            remove(owner, id)
            return@withLock
        }
        if (seat.reminded) return@withLock
        val session = venue.venue().sessionById[id] ?: return@withLock
        val start = ExpoTime.instant(session.day, session.startMin).toEpochMilli()
        val due = start - prefs.reminderLeadMin * 60_000L
        val now = work.configuration.clock.currentTimeMillis()
        val name = "$CHANNEL/$owner/$id"
        val scheduled = work.getWorkInfosForUniqueWorkFlow(name).first().firstOrNull { !it.state.isFinished }
        val tag = "${account.generation}/${seat.created}/$due"
        // A worker starting its own app at the due time must be allowed to deliver.
        if (now >= start || (now >= due && scheduled == null)) return@withLock
        if (!clockChanged && scheduled != null && tag in scheduled.tags) return@withLock
        val request = OneTimeWorkRequestBuilder<ReminderWorker>().addTag(CHANNEL).addTag(tag)
            .setInitialDelay((due - now).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("owner" to owner, "session_id" to id, "generation" to account.generation,
                "created" to seat.created))
            .build()
        work.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request).await()
    }
}

/** WorkManager restores persisted work at boot. Rebase its relative delay after a wall-clock adjustment. */
class ReminderClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_TIME_CHANGED) {
            val pending = goAsync()
            val op = WorkManager.getInstance(context).enqueueUniqueWork("rebase-session-reminders",
                ExistingWorkPolicy.APPEND_OR_REPLACE, OneTimeWorkRequestBuilder<ReminderClockWorker>().build())
            op.result.addListener({ pending.finish() }, { it.run() })
        }
    }
}

@HiltWorker
internal class ReminderClockWorker @AssistedInject constructor(
    @Assisted context: Context, @Assisted params: WorkerParameters, private val db: NexusDatabase,
    private val reminders: SessionReminderScheduler,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner = db.visitor().owner() ?: return Result.success()
        reminders.reconcile(owner, emptyList(), db.visitor().seats().first(), clockChanged = true)
        return Result.success()
    }
}

/** Persist delivery with the specific registration so a rebase or preference edit cannot alert twice. */
internal suspend fun NexusDatabase.postReminder(
    owner: String, id: String, generation: String?, created: Long, post: () -> Unit,
) = withTransaction {
    val dao = visitor()
    val account = dao.account()
    val seat = dao.seat(id)
    if (account?.owner == owner && seat?.status == RegistrationStatus.REGISTERED.wire && !seat.reminded &&
        (if (generation == null) account.generation.isEmpty() else generation == account.generation && created == seat.created)
    ) {
        post()
        dao.save(seat.copy(reminded = true))
    }
}

/** Verifies the seat and active account again immediately before posting. */
@HiltWorker
internal class ReminderWorker @AssistedInject constructor(
    @Assisted private val context: Context, @Assisted params: WorkerParameters, private val auth: AuthRepository,
    private val db: NexusDatabase, private val venue: VenueRepository, private val settings: VisitorSettings,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString("session_id") ?: return Result.failure()
        val owner = inputData.getString("owner") ?: return Result.failure()
        if (auth.currentOwner() != owner) return Result.success()
        val session = venue.venue().sessionById[id] ?: return Result.success()
        val prefs = settings.persisted.first()
        if (!prefs.remindersEnabled) return Result.success()
        val now = WorkManager.getInstance(context).configuration.clock.currentTimeMillis()
        val start = ExpoTime.instant(session.day, session.startMin).toEpochMilli()
        if (now >= start) return Result.success()
        if (now < start - prefs.reminderLeadMin * 60_000L) return Result.retry()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Session reminders", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            return Result.success()
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return Result.success()
        intent.putExtra("session_id", id)
        intent.action = "$CHANNEL/$owner/$id"
        val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(session.title).setContentText("Your registered session starts soon.")
            .setContentIntent(open).setOnlyAlertOnce(true).setAutoCancel(true).build()
        // Account cleanup and unregister both cancel posted notifications after their DB commit.
        db.postReminder(owner, id, inputData.getString("generation"), inputData.getLong("created", -1)) {
            manager.notify("$CHANNEL/$owner/$id", 0, notification)
        }
        return Result.success()
    }
}
