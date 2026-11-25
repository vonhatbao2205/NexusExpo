package com.nexus.expo.data

import android.app.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.RegistrationStatus
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val CHANNEL = "session_reminders"

/** Maintains unique notifications for confirmed seats, using real expo-local start times. */
internal class SessionReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context, private val venue: VenueRepository,
    private val settings: VisitorSettings,
) {
    private val work get() = WorkManager.getInstance(context)
    fun cancelAll() { work.cancelAllWorkByTag(CHANNEL) }
    fun cancel(owner: String, id: String) { work.cancelUniqueWork("$CHANNEL/$owner/$id") }

    suspend fun reconcile(owner: String, before: List<Seat>, after: List<Seat>) {
        val current = after.filter { it.status == RegistrationStatus.REGISTERED.wire }.associateBy { it.sessionId }
        before.filterNot { it.sessionId in current }.forEach { cancel(owner, it.sessionId) }
        for (id in current.keys) schedule(owner, id)
    }

    suspend fun schedule(owner: String, id: String) {
        val prefs = settings.persisted.first()
        val session = venue.venue().sessionById[id] ?: return
        val delay = ExpoTime.instant(session.day, session.startMin).toEpochMilli() -
            prefs.reminderLeadMin * 60_000L - System.currentTimeMillis()
        if (!prefs.remindersEnabled || delay <= 0) {
            cancel(owner, id)
            return
        }
        val request = OneTimeWorkRequestBuilder<ReminderWorker>().addTag(CHANNEL)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("owner" to owner, "session_id" to id))
            .build()
        work.enqueueUniqueWork("$CHANNEL/$owner/$id", ExistingWorkPolicy.REPLACE, request)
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
        if (auth.currentOwner() != owner || db.visitor().owner() != owner ||
            db.visitor().seat(id)?.status != RegistrationStatus.REGISTERED.wire || !settings.persisted.first().remindersEnabled
        ) return Result.success()
        val session = venue.venue().sessionById[id] ?: return Result.success()
        if (ExpoTime.instant(session.day, session.startMin).toEpochMilli() <= System.currentTimeMillis()) return Result.success()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Session reminders", NotificationManager.IMPORTANCE_DEFAULT))
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            return Result.success()
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return Result.success()
        intent.putExtra("session_id", id)
        intent.action = "$CHANNEL/$id"
        val open = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(session.title).setContentText("Your registered session starts soon.")
            .setContentIntent(open).setAutoCancel(true).build()
        manager.notify(id, 0, notification)
        return Result.success()
    }
}
