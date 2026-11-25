package com.nexus.expo.data

import androidx.lifecycle.*
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.user.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/** Refreshes snapshots on connection, reconnection and potentially coalesced row changes. */
@Singleton
internal class LiveVenue @Inject constructor(
    private val client: SupabaseClient, auth: AuthRepository, network: NetworkMonitor,
    work: SyncQueue, @ApplicationScope scope: CoroutineScope,
) {
    val counts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val slots = MutableStateFlow<List<BusySlot>>(emptyList())

    init {
        scope.launch(Dispatchers.Main.immediate) {
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(network.isOnline, auth.authState.map { it.owner() }.distinctUntilChanged()) { online, owner -> online to owner }
                    .collectLatest { (online, owner) ->
                        if (online) coroutineScope {
                            launch { watch("sessions") { counts.value = pages<CountRow>("sessions").associate { it.id to it.registered } } }
                            launch { watch("room_busy_slots") { slots.value = pages<RangeRow>("room_busy_slots").map { ExpoTime.range(it.room, it.during) } } }
                            if (owner != null && owner != GUEST) launch { watch("registrations") { work.schedule(owner) } }
                        }
                    }
            }
        }
    }

    private suspend inline fun <reified T : Any> pages(table: String): List<T> = buildList {
        do {
            val start = size.toLong()
            val page = client.from(table).select {
                order("id", Order.ASCENDING)
                range(start, start + 499)
            }.decodeList<T>()
            addAll(page)
        } while (page.size == 500)
    }

    private suspend fun watch(table: String, refresh: suspend () -> Unit) = withContext(Dispatchers.IO) {
        flow {
            val channel = client.channel("expo-$table")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>("public") { this.table = table }
                val joins = channel.status.filter { it == RealtimeChannel.Status.SUBSCRIBED }
                emitAll(merge(changes.map { Unit }, joins.map { Unit }).onStart {
                    emit(Unit)
                    channel.subscribe()
                }.conflate().map { refresh() })
            } finally {
                withContext(NonCancellable) { client.realtime.removeChannel(channel) }
            }
        }.retryWhen { _, n -> delay(1000L * (n + 1).coerceAtMost(30)); true }.collect()
    }
}
