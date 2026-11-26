package com.nexus.expo.data

import androidx.room.withTransaction
import com.nexus.expo.model.repository.*
import com.nexus.expo.model.user.*
import com.nexus.expo.model.venue.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

internal suspend fun VisitorDao.guestSeat(session: Session): Seat {
    val status = if (session.registeredBase < session.capacity) RegistrationStatus.REGISTERED else RegistrationStatus.WAITLISTED
    return Seat(session.id, status.wire, System.currentTimeMillis()).also { save(it) }
}

internal fun BusySlot.overlaps(other: BusySlot) =
    roomId == other.roomId && day == other.day && startMin < other.endMin && other.startMin < endMin

internal suspend fun VisitorDao.guestBooking(slot: BusySlot, title: String, baseline: List<BusySlot>): BookingResult {
    val mine = bookings().first()
    if (mine.size >= 10) return BookingResult.Failed(BookingFailure.LIMIT_REACHED)
    if (baseline.any(slot::overlaps) || mine.any { slot.overlaps(it.slot()) }) return BookingResult.Failed(BookingFailure.SLOT_TAKEN)
    val row = Booking(UUID.randomUUID().toString(), slot.roomId, slot.day, slot.startMin, slot.endMin, title, System.currentTimeMillis())
    save(row)
    return BookingResult.Booked(row.domain())
}

@Singleton
internal class SessionRegistrations @Inject constructor(
    private val db: NexusDatabase, private val auth: AuthRepository, private val venue: VenueRepository,
    private val remote: RemoteStore, private val gate: ReservationGate, private val reminders: SessionReminderScheduler,
    realtime: LiveVenue, @ApplicationScope scope: CoroutineScope,
) : RegistrationRepository {
    private val dao = db.visitor()
    override val registrations = auth.observe(emptyMap<String, Registration>()) {
        dao.seats().map { rows -> rows.associate { it.sessionId to it.domain() } }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    override val live = combine(flow { emit(venue.venue().sessions) }, realtime.counts, registrations, auth.authState) { sessions, counts, mine, state ->
        sessions.associate { s ->
            val guestSeat = if (mine[s.id]?.status == RegistrationStatus.REGISTERED) 1 else 0
            val live = if (state == AuthState.Guest) SessionLive(s.id, s.capacity, s.registeredBase + guestSeat)
                else counts[s.id] ?: SessionLive(s.id, s.capacity, s.registeredBase)
            s.id to live
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    override suspend fun register(sessionId: String): RegistrationResult = attempt {
        val owner = auth.currentOwner() ?: return RegistrationResult.Failed(RegistrationFailure.NOT_SIGNED_IN)
        val account = dao.requireAccount(owner)
        val session = venue.venue().sessionById[sessionId] ?: return RegistrationResult.Failed(RegistrationFailure.UNKNOWN)
        gate.mutex.withLock {
            dao.requireCurrent(account)
            if (owner == GUEST && dao.seat(sessionId) != null) return RegistrationResult.Failed(RegistrationFailure.ALREADY_REGISTERED)
            val server = if (owner == GUEST) null else remote.register(owner, sessionId)
            val row = db.withTransaction {
                dao.requireCurrent(account)
                server?.also { dao.save(it) } ?: dao.guestSeat(session)
            }
            reminders.schedule(owner, sessionId)
            if (row.status == RegistrationStatus.REGISTERED.wire) RegistrationResult.Registered(sessionId)
            else RegistrationResult.Waitlisted(sessionId)
        }
    }.getOrElse { it.registrationFailure() }

    override suspend fun cancel(sessionId: String) = attempt {
        val owner = auth.currentOwner() ?: throw VisitorSessionChanged()
        val account = dao.requireAccount(owner)
        gate.mutex.withLock {
            dao.requireCurrent(account)
            if (owner != GUEST) remote.delete("registrations", "session_id", sessionId, owner)
            db.withTransaction {
                dao.requireCurrent(account)
                dao.removeSeat(sessionId)
            }
            reminders.cancel(owner, sessionId)
        }
    }
}

@Singleton
internal class RoomReservations @Inject constructor(
    private val db: NexusDatabase, private val auth: AuthRepository, private val venue: VenueRepository,
    private val remote: RemoteStore, private val gate: ReservationGate, private val realtime: LiveVenue,
    @ApplicationScope scope: CoroutineScope,
) : RoomBookingRepository {
    private val dao = db.visitor()
    private val mine = auth.observe(emptyList<Booking>()) { dao.bookings() }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    override val myBookings = mine.map { rows -> rows.map(Booking::domain) }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    private val baseline = flow { emit(venue.venue()) }

    override val busy = combine(baseline, realtime.slots, mine) { v, remoteSlots, rows ->
        val slots = v.roomBaselineBusy.map { BusySlot(it.roomId, it.day, it.startMin, it.endMin, false) } + remoteSlots
        val own = rows.map(Booking::slot)
        val grouped = (slots.distinct().minus(own.map { it.copy(mine = false) }.toSet()) + own)
            .sortedWith(compareBy({ it.day }, { it.startMin }, { it.endMin })).groupBy { it.roomId }
        v.objects.filter { it.isBookable }.associate { it.id to grouped[it.id].orEmpty() }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    override suspend fun book(roomId: String, day: Int, startMin: Int, endMin: Int, title: String): BookingResult = attempt {
        val owner = auth.currentOwner() ?: throw VisitorSessionChanged()
        val account = dao.requireAccount(owner)
        val v = venue.venue()
        if (v.objectById[roomId]?.isBookable != true || day !in 1..3 || startMin !in 0..1439 ||
            endMin !in 1..1440 || endMin - startMin !in 1..180 || title.length > 80
        ) return BookingResult.Failed(BookingFailure.INVALID_RANGE)
        val slot = BusySlot(roomId, day, startMin, endMin, true)
        gate.mutex.withLock {
            dao.requireCurrent(account)
            val server = if (owner == GUEST) null else remote.book(owner, roomId, day, startMin, endMin, title)
            db.withTransaction {
                dao.requireCurrent(account)
                if (server == null) {
                    val ranges = v.roomBaselineBusy.map { BusySlot(it.roomId, it.day, it.startMin, it.endMin, false) }
                    dao.guestBooking(slot, title, ranges + realtime.slots.value)
                } else {
                    dao.save(server)
                    BookingResult.Booked(server.domain())
                }
            }
        }
    }.getOrElse { it.bookingFailure() }

    override suspend fun cancel(bookingId: String) = attempt {
        val owner = auth.currentOwner() ?: throw VisitorSessionChanged()
        val account = dao.requireAccount(owner)
        gate.mutex.withLock {
            dao.requireCurrent(account)
            if (owner != GUEST) remote.delete("room_bookings", "id", bookingId, owner)
            db.withTransaction { dao.requireCurrent(account); dao.removeBooking(bookingId) }
        }
    }
}
