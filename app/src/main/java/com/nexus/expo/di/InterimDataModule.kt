package com.nexus.expo.di

import android.content.Context
import com.nexus.expo.model.repository.FavoritesRepository
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.RoomBookingRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.routing.RouteEngine
import com.nexus.expo.model.user.BookingFailure
import com.nexus.expo.model.user.BookingResult
import com.nexus.expo.model.user.BusySlot
import com.nexus.expo.model.user.PlanItem
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.Registration
import com.nexus.expo.model.user.RegistrationResult
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.user.RoomBooking
import com.nexus.expo.model.user.SessionLive
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.routing.RouteEngineFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Interim in-memory implementations used until the offline-first `:core:data` module is wired in. */
@Singleton
class InterimVenueRepository @Inject constructor(@ApplicationContext private val context: Context) : VenueRepository {
    private val mutex = Mutex()
    private var cached: Venue? = null
    override suspend fun venue(): Venue = mutex.withLock {
        cached ?: withContext(Dispatchers.Default) {
            val text = context.assets.open("venue/nexus_expo_2026.json").bufferedReader().use { it.readText() }
            Json { ignoreUnknownKeys = true }.decodeFromString(Venue.serializer(), text)
        }.also { cached = it }
    }
}

@Singleton
class InterimPlanRepository @Inject constructor() : PlanRepository {
    private val state = MutableStateFlow<List<PlanItem>>(emptyList())
    override val items: StateFlow<List<PlanItem>> = state
    override suspend fun add(itemId: String, kind: PlanItemKind) = state.update { l ->
        if (l.any { it.itemId == itemId }) l else l + PlanItem(itemId, kind, l.size, addedAtEpochMs = System.currentTimeMillis())
    }
    override suspend fun remove(itemId: String) = state.update { l -> l.filterNot { it.itemId == itemId }.mapIndexed { i, p -> p.copy(sortOrder = i) } }
    override suspend fun reorder(orderedIds: List<String>) = state.update { l ->
        val byId = l.associateBy { it.itemId }
        orderedIds.mapNotNull { byId[it] }.mapIndexed { i, p -> p.copy(sortOrder = i) }
    }
    override suspend fun setNote(itemId: String, note: String) = state.update { l -> l.map { if (it.itemId == itemId) it.copy(note = note) else it } }
    override suspend fun clear() { state.value = emptyList() }
}

@Singleton
class InterimFavoritesRepository @Inject constructor() : FavoritesRepository {
    private val state = MutableStateFlow<Set<String>>(emptySet())
    override val favorites: StateFlow<Set<String>> = state
    override suspend fun toggle(objectId: String) = state.update { if (objectId in it) it - objectId else it + objectId }
}

@Singleton
class InterimRegistrationRepository @Inject constructor(private val venues: VenueRepository) : RegistrationRepository {
    private val regs = MutableStateFlow<Map<String, Registration>>(emptyMap())
    private val seats = MutableStateFlow<Map<String, SessionLive>>(emptyMap())
    override val registrations: StateFlow<Map<String, Registration>> = regs
    override val live: StateFlow<Map<String, SessionLive>> = seats

    private suspend fun ensureSeats() {
        if (seats.value.isEmpty()) seats.value = venues.venue().sessions.associate { it.id to SessionLive(it.id, it.capacity, it.registeredBase) }
    }

    override suspend fun register(sessionId: String): RegistrationResult {
        ensureSeats()
        val s = seats.value[sessionId] ?: return RegistrationResult.Failed(com.nexus.expo.model.user.RegistrationFailure.UNKNOWN)
        val status = if (s.isFull) RegistrationStatus.WAITLISTED else RegistrationStatus.REGISTERED
        regs.update { it + (sessionId to Registration(sessionId, status, System.currentTimeMillis())) }
        if (status == RegistrationStatus.REGISTERED) seats.update { it + (sessionId to s.copy(registered = s.registered + 1)) }
        return if (status == RegistrationStatus.REGISTERED) RegistrationResult.Registered(sessionId) else RegistrationResult.Waitlisted(sessionId)
    }

    override suspend fun cancel(sessionId: String): Result<Unit> {
        val r = regs.value[sessionId] ?: return Result.success(Unit)
        regs.update { it - sessionId }
        if (r.status == RegistrationStatus.REGISTERED) seats.update { m -> m[sessionId]?.let { m + (sessionId to it.copy(registered = it.registered - 1)) } ?: m }
        return Result.success(Unit)
    }
}

@Singleton
class InterimRoomBookingRepository @Inject constructor(private val venues: VenueRepository) : RoomBookingRepository {
    private val mine = MutableStateFlow<List<RoomBooking>>(emptyList())
    private val busyState = MutableStateFlow<Map<String, List<BusySlot>>>(emptyMap())
    override val myBookings: StateFlow<List<RoomBooking>> = mine
    override val busy: StateFlow<Map<String, List<BusySlot>>> = busyState

    private suspend fun ensure() {
        if (busyState.value.isEmpty()) {
            busyState.value = venues.venue().roomBaselineBusy.groupBy { it.roomId }
                .mapValues { (_, l) -> l.map { BusySlot(it.roomId, it.day, it.startMin, it.endMin, mine = false) } }
        }
    }

    override suspend fun book(roomId: String, day: Int, startMin: Int, endMin: Int, title: String): BookingResult {
        ensure()
        if (endMin <= startMin) return BookingResult.Failed(BookingFailure.INVALID_RANGE)
        val overlap = busyState.value[roomId].orEmpty().any { it.day == day && it.startMin < endMin && startMin < it.endMin }
        if (overlap) return BookingResult.Failed(BookingFailure.SLOT_TAKEN)
        val b = RoomBooking(UUID.randomUUID().toString(), roomId, day, startMin, endMin, title, System.currentTimeMillis())
        mine.update { it + b }
        busyState.update { m -> m + (roomId to (m[roomId].orEmpty() + BusySlot(roomId, day, startMin, endMin, mine = true))) }
        return BookingResult.Booked(b)
    }

    override suspend fun cancel(bookingId: String): Result<Unit> {
        val b = mine.value.firstOrNull { it.id == bookingId } ?: return Result.success(Unit)
        mine.update { l -> l.filterNot { it.id == bookingId } }
        busyState.update { m -> m + (b.roomId to m[b.roomId].orEmpty().filterNot { it.mine && it.day == b.day && it.startMin == b.startMin }) }
        return Result.success(Unit)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class InterimDataModule {
    @Binds abstract fun venue(impl: InterimVenueRepository): VenueRepository
    @Binds abstract fun plan(impl: InterimPlanRepository): PlanRepository
    @Binds abstract fun favorites(impl: InterimFavoritesRepository): FavoritesRepository
    @Binds abstract fun registrations(impl: InterimRegistrationRepository): RegistrationRepository
    @Binds abstract fun rooms(impl: InterimRoomBookingRepository): RoomBookingRepository

    companion object {
        @Provides @Singleton fun routeEngine(): RouteEngine = RouteEngineFactory.create()
    }
}
