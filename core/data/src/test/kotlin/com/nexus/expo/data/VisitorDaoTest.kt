package com.nexus.expo.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import com.nexus.expo.model.user.*
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.SessionKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VisitorDaoTest {
    private lateinit var db: NexusDatabase
    private lateinit var dao: VisitorDao

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), NexusDatabase::class.java).build()
        dao = db.visitor()
    }

    @After fun close() = db.close()

    @Test fun planIsReadInVisitorOrderAndSignOutClearsAllTables() = runBlocking {
        val late = SavedPlan("B", "booth", 2, "bring sketches", 100)
        val early = SavedPlan("A", "room", 1, "", 101)
        dao.setAccount(LocalAccount(owner = "owner"))
        dao.save(late)
        dao.save(early)
        dao.save(Favorite("B"))
        dao.save(Seat("S", "registered", 10))
        dao.save(Booking("K", "R", 2, 600, 630, "Meet", 20))
        dao.enqueue(Collection.PLAN, "B", false)
        assertEquals(listOf(early, late), dao.plans().first())
        assertEquals("bring sketches", dao.plan("B")!!.domain().note)
        db.withTransaction { dao.clearVisitor() }
        assertNull(dao.owner())
        assertTrue(dao.plans().first().isEmpty())
        assertTrue(dao.favorites().first().isEmpty())
        assertTrue(dao.seats().first().isEmpty())
        assertTrue(dao.bookings().first().isEmpty())
        assertTrue(dao.pending().isEmpty())
    }

    @Test fun aConfirmedGuestSeatUsesLastPlaceAndFullSessionWaitlists() = runBlocking {
        val available = Session("S", "Talk", SessionKind.TALK, "H", "SPACE", 1, 600, 630, 2, 1, emptyList(), "", "Beginner", "EN")
        val full = available.copy(id = "F", registeredBase = 2)
        val registered = db.withTransaction { dao.guestSeat(available) }.domain()
        val waitlisted = db.withTransaction { dao.guestSeat(full) }.domain()
        assertEquals(RegistrationStatus.REGISTERED, registered.status)
        assertEquals(RegistrationStatus.WAITLISTED, waitlisted.status)
        assertEquals(2, dao.seats().first().size)
        dao.removeSeat("S")
        assertNull(dao.seat("S"))
    }

    @Test fun baselineAndPersonalRangesAreHalfOpenAndScopedToRoomAndDay() = runBlocking {
        val baseline = listOf(BusySlot("R", 1, 600, 660, false))
        suspend fun book(day: Int, start: Int, end: Int, room: String = "R") =
            db.withTransaction { dao.guestBooking(BusySlot(room, day, start, end, true), "Review", baseline) }
        assertEquals(BookingResult.Failed(BookingFailure.SLOT_TAKEN), book(1, 640, 680))
        assertTrue(book(1, 660, 700) is BookingResult.Booked)
        assertEquals(BookingResult.Failed(BookingFailure.SLOT_TAKEN), book(1, 680, 690))
        assertTrue(book(2, 660, 700) is BookingResult.Booked)
        assertTrue(book(1, 660, 700, "S") is BookingResult.Booked)
        assertEquals(3, dao.bookings().first().size)
    }

    @Test fun guestsHaveTheSameTenBookingLimitAsAccounts() = runBlocking {
        repeat(10) { i -> dao.save(Booking("k$i", "R", 1, i * 15, (i + 1) * 15, "", 0)) }
        assertEquals(BookingResult.Failed(BookingFailure.LIMIT_REACHED),
            dao.guestBooking(BusySlot("R", 3, 600, 620, true), "", emptyList()))
    }

    @Test fun addEditRemoveBeforeDispatchLeavesNoRemoteOperation() = runBlocking {
        for (collection in Collection.entries) {
            dao.enqueue(collection, "A", remove = false, newItem = true)
            dao.enqueue(collection, "A", remove = false)
            dao.enqueue(collection, "A", remove = true)
        }
        assertTrue(dao.pending().isEmpty())
    }

    @Test fun uncertainDeliveryRequiresDeleteAndStaleAcknowledgementCannotEraseIt() = runBlocking {
        dao.enqueue(Collection.PLAN, "A", false, true)
        val pending = dao.pending().single()
        dao.save(pending.copy(knownAbsent = false))
        dao.enqueue(Collection.PLAN, "A", true)
        dao.acknowledge(pending.revision)
        assertTrue(dao.pending().single().remove)
        assertNotEquals(pending.revision, dao.pending().single().revision)
        dao.enqueue(Collection.PLAN, "A", false, true)
        assertFalse(dao.pending().single().knownAbsent)
    }

    @Test fun signingInUploadsOnlyGuestPlanAndFavorites() = runBlocking {
        db.switchVisitor(GUEST)
        val plan = SavedPlan("P", "hall", 4, "meet here", 12)
        dao.save(plan)
        dao.save(Favorite("F"))
        dao.save(Seat("S", "registered", 12))
        dao.save(Booking("B", "R", 1, 600, 615, "guest", 12))
        db.switchVisitor("account")
        assertEquals("account", dao.owner())
        assertEquals(plan, dao.plan("P"))
        assertEquals(listOf("F"), dao.favorites().first())
        assertEquals(setOf(Collection.PLAN to "P", Collection.FAVORITE to "F"),
            dao.pending().map { it.collection to it.itemId }.toSet())
        assertTrue(dao.seats().first().isEmpty())
        assertTrue(dao.bookings().first().isEmpty())
        db.switchVisitor(null)
        db.switchVisitor(GUEST)
        assertTrue(dao.plans().first().isEmpty())
        assertTrue(dao.pending().isEmpty())
    }

    @Test fun inFlightPullPreservesNewerNotesAndFavoriteTombstones() = runBlocking {
        db.switchVisitor("alice")
        val plan = SavedPlan("P", "session", 0, "latest note", 1)
        dao.save(plan)
        dao.enqueue(Collection.PLAN, "P", false)
        dao.enqueue(Collection.FAVORITE, "removed", true)
        val snapshot = Snapshot(listOf(plan.copy(note = "old note")), listOf("removed", "new"),
            listOf(Seat("S", "waitlisted", 100)), listOf(Booking("B", "R", 1, 600, 620, "Remote", 9)))
        db.applySnapshot("alice", snapshot)
        assertEquals(plan, dao.plan("P"))
        assertEquals(listOf("new"), dao.favorites().first())
        assertEquals(snapshot.seats, dao.seats().first())
        assertEquals(snapshot.bookings, dao.bookings().first())
        assertEquals(true, dao.hydrated())
        db.switchVisitor("bob")
        assertNull(db.applySnapshot("alice", snapshot))
        assertTrue(dao.plans().first().isEmpty())
        assertTrue(dao.bookings().first().isEmpty())
    }

    @Test fun failedTransactionRollsBackLocalEditAndOutboxTogether() = runBlocking {
        runCatching {
            db.withTransaction {
                dao.save(Favorite("A"))
                dao.enqueue(Collection.FAVORITE, "A", false, true)
                error("interrupted")
            }
        }
        assertFalse(dao.favorite("A"))
        assertTrue(dao.pending().isEmpty())
    }
}
