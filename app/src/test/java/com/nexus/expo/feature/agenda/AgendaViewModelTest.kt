package com.nexus.expo.feature.agenda

import androidx.lifecycle.SavedStateHandle
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.testing.MemoryPlan
import com.nexus.expo.testing.MemoryRegistrations
import com.nexus.expo.testing.VenueFixture
import com.nexus.expo.testing.ViewModelFixture
import com.nexus.expo.testing.awaitState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgendaViewModelTest : ViewModelFixture() {
    @Test fun badgeCountsIgnoreFiltersAndCountEachPersonalSessionOnceOnItsOwnDay() = runTest {
        val sessions = VenueFixture.dataset.sessions
        val (both, saved, registered) = sessions.filter { it.day == 1 }
        val otherDay = sessions.first { it.day == 2 }
        val plan = MemoryPlan()
        val regs = MemoryRegistrations()
        plan.add(both.id, PlanItemKind.SESSION)
        plan.add(saved.id, PlanItemKind.SESSION)
        regs.register(both.id)
        regs.register(registered.id)
        regs.register(otherDay.id)
        val vm = track(AgendaViewModel(SavedStateHandle(), VenueFixture, plan, regs, ExpoClock()))
        subscribe(vm.state)
        vm.setQuery("no such session")
        vm.setMineOnly(true)
        vm.toggleTrack(saved.zoneId)
        vm.toggleKind(registered.kind)
        runCurrent()

        val counts = VenueFixture.dataset.days.associate { day -> day.index to sessions.count { it.day == day.index } }
        val today = requireNotNull(vm.state.value)
        assertTrue(today.groups.isEmpty())
        assertEquals(counts, today.dayCounts)
        assertEquals(3, today.mineCount)
        assertTrue(today.isToday)

        vm.setDay(2)
        runCurrent()
        val tomorrow = requireNotNull(vm.state.value)
        assertEquals(counts, tomorrow.dayCounts)
        assertEquals(1, tomorrow.mineCount)
        assertFalse(tomorrow.isToday)
    }

    @Test fun clearingTracksAndKindsKeepsDayMineAndQuery() = runTest {
        val session = VenueFixture.dataset.sessions.first { it.day == 2 }
        val regs = MemoryRegistrations()
        regs.register(session.id)
        val vm = track(AgendaViewModel(SavedStateHandle(), VenueFixture, MemoryPlan(), regs, ExpoClock()))
        subscribe(vm.state)
        vm.setDay(2)
        vm.setMineOnly(true)
        vm.setQuery(session.title)
        val tracks = VenueFixture.dataset.zones.take(2).map { it.id }
        tracks.forEach(vm::toggleTrack)
        vm.toggleKind(session.kind)
        runCurrent()
        assertEquals(3, requireNotNull(vm.state.value).filterCount)

        vm.clearTracksAndKinds()
        runCurrent()
        val cleared = requireNotNull(vm.state.value)
        assertEquals(0, cleared.filterCount)
        assertEquals(AgendaFilter(day = 2, query = session.title, mineOnly = true), cleared.filter)
        assertEquals(listOf(session), cleared.groups.flatMap { it.second })
    }

    @Test fun daySwitchAndMyAgendaShowOnlyPlannedOrRegisteredSessionsForThatDay() = runTest {
        val sessions = VenueFixture.dataset.sessions
        val dayOne = sessions.first { it.day == 1 }
        val dayTwo = sessions.filter { it.day == 2 }
        val plan = MemoryPlan()
        val regs = MemoryRegistrations()
        plan.add(dayOne.id, PlanItemKind.SESSION)
        regs.register(dayTwo[0].id)
        val vm = track(AgendaViewModel(SavedStateHandle(), VenueFixture, plan, regs, ExpoClock()))
        subscribe(vm.state)

        fun AgendaUiState.sessionIds() = groups.flatMap { (_, group) -> group.map { it.id } }.toSet()
        assertEquals(sessions.filter { it.day == 1 }.map { it.id }.toSet(), vm.state.awaitState().sessionIds())
        vm.setDay(2)
        assertEquals(dayTwo.map { it.id }.toSet(), vm.state.awaitState { it.day == 2 }.sessionIds())
        vm.togglePlan(dayTwo[1].id).join()
        vm.setMineOnly(true)
        val mine = vm.state.awaitState { it.filter.mineOnly && dayTwo[1].id in it.planned }
        assertEquals(setOf(dayTwo[0].id, dayTwo[1].id), mine.sessionIds())
        vm.setDay(1)
        assertEquals(setOf(dayOne.id), vm.state.awaitState { it.day == 1 }.sessionIds())
        vm.setMineOnly(false)
        assertEquals(sessions.filter { it.day == 1 }.map { it.id }.toSet(),
            vm.state.awaitState { !it.filter.mineOnly }.sessionIds())
    }
}
