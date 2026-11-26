package com.nexus.expo.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.room.withTransaction
import androidx.work.*
import com.nexus.expo.model.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class SyncQueue @Inject constructor(@ApplicationContext private val context: Context) {
    fun schedule(owner: String, refresh: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setInputData(workDataOf("owner" to owner, "refresh" to refresh))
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

    suspend fun run(owner: String, refresh: Boolean = true) {
        val account = dao.account()?.takeIf { it.owner == owner } ?: return
        // Take one batch. Edits made during a push have their own revision and work request.
        val batch = dao.pending()
        if (batch.isEmpty() && !refresh) return
        for (candidate in batch) {
            val (op, plan) = db.withTransaction {
                if (!dao.isCurrent(account)) return@withTransaction null
                val op = dao.pending(candidate.collection, candidate.itemId)
                if (op?.revision != candidate.revision) return@withTransaction null
                // The server may commit even if the response never arrives.
                if (op.knownAbsent) dao.save(op.copy(knownAbsent = false))
                op to if (op.collection == Collection.PLAN && !op.remove) dao.plan(op.itemId) else null
            } ?: continue
            try {
                remote.push(owner, op, plan)
            } catch (error: PostgrestRestException) {
                // Retain invalid rows for correction, but allow independent edits and pulls.
                if (error.code !in setOf("22001", "23514")) throw error
                continue
            }
            // A realtime pull already in flight must still see the pending revision.
            gate.mutex.withLock {
                db.withTransaction { if (dao.isCurrent(account)) dao.acknowledge(candidate.revision) }
            }
        }
        pull(account)
    }

    suspend fun pull(account: LocalAccount) = gate.mutex.withLock {
        if (!dao.isCurrent(account)) return@withLock
        val snapshot = remote.snapshot(account.owner)
        val previous = db.applySnapshot(account, snapshot) ?: return@withLock
        reminders.reconcile(account.owner, previous, snapshot.seats)
    }

    suspend fun pullBookings(account: LocalAccount) = gate.mutex.withLock {
        if (!dao.isCurrent(account)) return@withLock
        val bookings = remote.bookings(account.owner)
        db.withTransaction {
            if (dao.isCurrent(account)) dao.replaceBookings(bookings)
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
        // A preceding request may already have drained this edit. Retried pulls must still finish.
        val refresh = inputData.getBoolean("refresh", true) || runAttemptCount > 0
        return attempt { sync.run(owner, refresh); Result.success() }.getOrElse { Result.retry() }
    }
}
