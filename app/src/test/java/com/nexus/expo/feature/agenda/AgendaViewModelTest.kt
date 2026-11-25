package com.nexus.expo.feature.agenda

import androidx.lifecycle.SavedStateHandle
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.testing.MemoryPlan
import com.nexus.expo.testing.MemoryRegistrations
import com.nexus.expo.testing.VenueFixture
import com.nexus.expo.testing.ViewModelFixture
import com.nexus.expo.testing.awaitState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AgendaViewModelTest : ViewModelFixture() {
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
