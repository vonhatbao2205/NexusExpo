package com.nexus.expo.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.*
import com.nexus.expo.model.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SyncQueue @Inject constructor(@ApplicationContext private val context: Context) {
    fun schedule(owner: String) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(workDataOf("owner" to owner))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("visitor-sync-$owner", ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }
}

/** Serializes authoritative pulls with booking and registration changes, without blocking plan edits. */
@Singleton
internal class ReservationGate @Inject constructor() {
    val mutex = Mutex()
}

internal class VisitorSync @Inject constructor(
    private val db: NexusDatabase, private val remote: RemoteStore, private val gate: ReservationGate,
    private val reminders: SessionReminderScheduler,
) {
    private val dao = db.visitor()

    suspend fun run(owner: String) {
        while (true) {
            val (op, plan) = db.withTransaction {
                if (dao.owner() != owner) return@withTransaction null
                val next = dao.pending().firstOrNull() ?: return@withTransaction null
                // An HTTP response can be lost after commit. From this point a delete must reach the server.
                if (next.knownAbsent) dao.save(next.copy(knownAbsent = false))
                next to if (next.collection == Collection.PLAN && !next.remove) dao.plan(next.itemId) else null
            } ?: break
            remote.push(owner, op, plan)
            dao.acknowledge(op.revision)
        }
        gate.mutex.withLock {
            if (dao.owner() != owner) return
            val snapshot = remote.snapshot(owner)
            val previous = db.applySnapshot(owner, snapshot) ?: return
            reminders.reconcile(owner, previous, snapshot.seats)
        }
    }
}

/** Drains durable edits for the work request's account and reconciles its server snapshot. */
@HiltWorker
internal class SyncWorker @AssistedInject constructor(
    @Assisted context: Context, @Assisted params: WorkerParameters,
    private val auth: AuthRepository, private val sync: VisitorSync,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val owner = inputData.getString("owner") ?: return Result.failure()
        if (auth.currentOwner() != owner) return Result.success()
        return attempt { sync.run(owner); Result.success() }.getOrElse { Result.retry() }
    }
}
