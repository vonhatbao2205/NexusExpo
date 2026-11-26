package com.nexus.expo.data

import androidx.work.*
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SessionReminderSchedulerTest {
    @Test fun repeatedPullsReuseWorkClockChangesRebaseAndUnregisterCancels() = runBlocking {
        VisitorFixture().use { f ->
            val session = f.venue.venue().sessions.first()
            val due = ExpoTime.instant(session.day, session.startMin).toEpochMilli() - 600_000
            var now = due - 60_000
            val config = Configuration.Builder().setClock { now }.build()
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, config)
            val work = WorkManager.getInstance(f.context)
            val name = "session_reminders/guest/${session.id}"
            suspend fun active() = work.getWorkInfosForUniqueWorkFlow(name).first().filterNot { it.state.isFinished }
            f.db.switchVisitor(GUEST)
            val seat = Seat(session.id, "registered", 99)
            f.dao.save(seat)
            f.reminders.schedule(GUEST, session.id)
            val first = active().single()
            f.reminders.reconcile(GUEST, listOf(seat), listOf(seat))
            assertEquals(first.id, active().single().id)
            now -= 30_000
            f.reminders.reconcile(GUEST, emptyList(), listOf(seat), clockChanged = true)
            val rebased = active().single()
            assertNotEquals(first.id, rebased.id)
            assertEquals(90_000, rebased.initialDelayMillis)
            now = due
            f.reminders.reconcile(GUEST, listOf(seat), listOf(seat))
            assertEquals(rebased.id, active().single().id)
            f.dao.removeSeat(session.id)
            f.reminders.reconcile(GUEST, listOf(seat), emptyList())
            assertTrue(active().isEmpty())
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }
}
