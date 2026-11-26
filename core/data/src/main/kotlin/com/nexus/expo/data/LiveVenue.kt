package com.nexus.expo.data

import androidx.lifecycle.*
import dagger.Lazy
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.user.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.realtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/** Batch bursts before reading, and retain one trailing invalidation while a read is in flight. */
internal suspend fun Flow<Unit>.refreshOnChanges(refresh: suspend () -> Unit) = coroutineScope {
    val pending = conflate().produceIn(this)
    for (signal in pending) {
        delay(250)
        pending.tryReceive()
        refresh()
    }
}

/** Owns the foreground subscriptions and reconciles authoritative rows after each join. */
@Singleton
internal class LiveVenue @Inject constructor(
    clients: SupabaseClientHolder, auth: AuthRepository, network: Lazy<NetworkMonitor>,
    remote: RemoteStore, db: NexusDatabase, sync: VisitorSync, @ApplicationScope scope: CoroutineScope,
) {
    val counts = MutableStateFlow<Map<String, SessionLive>>(emptyMap())
    val slots = MutableStateFlow<List<BusySlot>>(emptyList())

    init {
        scope.launch(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                auth.authState.map { (it as? AuthState.SignedIn)?.profile?.id }.distinctUntilChanged().collectLatest { owner ->
                    if (owner == null) return@collectLatest
                    val connectivity = withContext(Dispatchers.IO) { network.get() }
                    combine(connectivity.isOnline, db.visitor().observeAccount()) { online, visit ->
                        visit?.takeIf { online && it.owner == owner }?.copy(hydrated = false)
                    }.distinctUntilChanged().collectLatest visit@{ account ->
                        if (account == null) return@visit
                        val client = clients.get()
                        coroutineScope {
                            launch { client.watchTable("sessions") { counts.value = remote.counts() } }
                            launch {
                                client.watchTable("room_busy_slots") {
                                    slots.value = remote.slots()
                                    sync.pullBookings(account)
                                }
                            }
                            launch { client.watchTable("registrations") { sync.pull(account) } }
                        }
                    }
                }
            }
        }
    }
}

internal suspend fun SupabaseClient.watchTable(table: String, refresh: suspend () -> Unit) = withContext(Dispatchers.IO) {
    var backoff = 1000L
    while (isActive) {
        try {
            tableChanges(table).refreshOnChanges {
                refresh()
                backoff = 1000L
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        }
        delay(backoff)
        backoff = (backoff * 2).coerceAtMost(30_000)
    }
}

private fun SupabaseClient.tableChanges(table: String): Flow<Unit> = channelFlow {
    val channel = channel("expo-$table")
    try {
        coroutineScope {
            val rows = channel.postgresChangeFlow<PostgresAction>("public") { this.table = table }
            launch { rows.collect { trySend(Unit) } }
            launch {
                channel.systemFlow().collect {
                    if (it.status == "error") error("Realtime replication failed for $table")
                    if (it.status == "ok") trySend(Unit)
                }
            }
            trySend(Unit) // REST is still useful if the WebSocket is unavailable.
            channel.subscribe()
            channel.status.collect { status ->
                when (status) {
                    RealtimeChannel.Status.SUBSCRIBED -> trySend(Unit)
                    RealtimeChannel.Status.UNSUBSCRIBED -> error("Realtime channel closed: $table")
                    else -> Unit
                }
            }
        }
    } finally {
        withContext(NonCancellable) {
            // removeChannel leaves a pending SDK rejoin alive when called mid-subscribe.
            try {
                if (channel.status.value == RealtimeChannel.Status.SUBSCRIBING) channel.unsubscribe()
            } finally {
                realtime.removeChannel(channel)
            }
        }
    }
}
