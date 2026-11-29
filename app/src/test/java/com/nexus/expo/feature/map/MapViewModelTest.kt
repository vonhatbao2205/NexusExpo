package com.nexus.expo.feature.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.core.MapFocusBus
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.routing.KotlinRouteEngine
import com.nexus.expo.testing.BaselineRooms
import com.nexus.expo.testing.MemoryFavorites
import com.nexus.expo.testing.MemoryPlan
import com.nexus.expo.testing.MemoryRegistrations
import com.nexus.expo.testing.VenueFixture
import com.nexus.expo.testing.ViewModelFixture
import com.nexus.expo.testing.awaitState
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings fake: default visitor preferences (step-free off, 72 m/min). */
private class MemorySettings : com.nexus.expo.model.repository.SettingsRepository {
    override val settings = kotlinx.coroutines.flow.MutableStateFlow(com.nexus.expo.model.user.AppSettings())
    override suspend fun update(transform: (com.nexus.expo.model.user.AppSettings) -> com.nexus.expo.model.user.AppSettings) {
        settings.value = transform(settings.value)
    }
}

class MapViewModelTest : ViewModelFixture() {
    private val plan = MemoryPlan()
    private val favorites = MemoryFavorites()
    private val registrations = MemoryRegistrations()
    private val rooms = BaselineRooms()
    private val venue = VenueFixture.dataset

    private companion object {
        // Like the app, share one clock (and its ticker). Each test sets its preview time.
        val clock = ExpoClock()
        const val MORNING = 10 * 60
    }

    private suspend fun TestScope.openMap(handle: SavedStateHandle = SavedStateHandle()): MapViewModel {
        val vm = track(MapViewModel(handle, VenueFixture, plan, favorites, registrations, rooms,
            KotlinRouteEngine(), clock, MapFocusBus(), MemorySettings()))
        subscribe(vm.state)
        vm.state.awaitState()
        vm.setTime(1, MORNING)
        vm.state.awaitState { it.simulatedClock && it.day == 1 && it.minute == MORNING }
        return vm
    }

    @Test fun tapSelectsAndTappingAgainOrOnEmptySpaceDeselects() = runTest {
        val vm = openMap()
        val booth = "ROB-01"
        suspend fun tapAndCheck(id: String?, expected: String?, tab: SheetTab) {
            vm.onCanvasTap(id)
            val state = vm.state.awaitState { it.saved.selectedId == expected }
            assertEquals(expected, state.selected?.id)
            assertEquals(tab, state.saved.sheetTab)
        }
        tapAndCheck(booth, booth, SheetTab.DETAILS)
        tapAndCheck(booth, null, SheetTab.EXPLORE)
        tapAndCheck(booth, booth, SheetTab.DETAILS)
        tapAndCheck(null, null, SheetTab.EXPLORE)
    }

    @Test fun tappingAnotherObjectOnlyMovesSelection() = runTest {
        favorites.toggle("ROB-03")
        plan.add("ROB-02", PlanItemKind.BOOTH)
        val vm = openMap()
        vm.onCanvasTap("ROB-01")
        val before = vm.state.awaitState { it.selected?.id == "ROB-01" && it.tour != null }
        vm.onCanvasTap("ROB-02")
        val after = vm.state.awaitState { it.selected?.id == "ROB-02" }
        assertEquals(before.copy(saved = before.saved.copy(selectedId = "ROB-02")), after)
    }

    private fun assertPlan(state: MapUiState, vararg ids: String) {
        assertEquals(ids.toList(), state.plan.map { it.item.itemId })
        assertEquals(ids.indices.map { it + 1 }, state.plan.map { it.order })
        assertEquals(ids.withIndex().associate { it.value to it.index + 1 },
            state.facts.mapValues { it.value.planOrder }.filterValues { it != null })
    }

    @Test fun longPressAddsMultipleStopsAndTogglesOneOutOfThePlan() = runTest {
        val vm = openMap()
        vm.onCanvasLongPress("ROB-03")
        assertPlan(vm.state.awaitState { it.plan.size == 1 }, "ROB-03")
        vm.onCanvasLongPress("ROB-01")
        assertPlan(vm.state.awaitState { it.plan.size == 2 }, "ROB-03", "ROB-01")
        vm.movePlanItem(1, 0)
        assertPlan(vm.state.awaitState { it.plan.first().item.itemId == "ROB-01" }, "ROB-01", "ROB-03")
        vm.onCanvasLongPress("ROB-01")
        assertPlan(vm.state.awaitState { it.plan.size == 1 }, "ROB-03")
    }

    @Test fun sheetRemovalClearsThePinInTheSameStateAsThePlanRow() = runTest {
        plan.add("ROB-01", PlanItemKind.BOOTH)
        plan.add("ROB-02", PlanItemKind.BOOTH)
        val vm = openMap()
        assertPlan(vm.state.awaitState(), "ROB-01", "ROB-02")
        vm.removePlanItem("ROB-01")
        val removed = vm.state.awaitState { it.plan.size == 1 }
        assertNull(removed.facts.getValue("ROB-01").planOrder)
        assertPlan(removed, "ROB-02")
    }

    @Test fun combinedFiltersRankExactCodesAndPreserveAHiddenSelection() = runTest {
        // Each favorite or plan stop witnesses a different filter condition.
        listOf("SUM-HALL", "CORE-HALL", "CNF-R01", "ROB-STAGE").forEach { favorites.toggle(it) }
        plan.add("SRV-EV1-L1", PlanItemKind.BOOTH)
        val vm = openMap()
        vm.onCanvasTap("ROB-STAGE")
        val before = vm.state.awaitState { it.selected?.id == "ROB-STAGE" }
        vm.toggleZone("CONFERENCE")
        vm.toggleZone("CORE")
        vm.toggleKind(KindFilter.STAGES)
        vm.toggleKind(KindFilter.SERVICES)
        vm.toggleStatus(StatusFilter.FAVORITES)
        vm.toggleStatus(StatusFilter.IN_PLAN)
        val filter = MapFilter(zones = setOf("CONFERENCE", "CORE"), kinds = setOf(KindFilter.STAGES, KindFilter.SERVICES),
            statuses = setOf(StatusFilter.FAVORITES, StatusFilter.IN_PLAN))
        val grouped = vm.state.awaitState { it.saved.filter == filter }
        assertEquals(setOf("SUM-HALL", "CORE-HALL", "SRV-EV1-L1"), grouped.resultIds.toSet())

        // SUM is Summit Hall's exact code. The lift to Summit Level also matches by name.
        vm.setQuery("sum")
        val searched = vm.state.awaitState { it.saved.filter == filter.copy(query = "sum") }
        assertEquals(listOf("SUM-HALL", "SRV-EV1-L1"), searched.resultIds)
        assertEquals(before.facts.keys, searched.facts.keys)
        assertEquals(searched.resultIds.toSet(), searched.facts.filterValues { it.matches }.keys)
        assertEquals("ROB-STAGE", searched.selected?.id)
        assertFalse(searched.facts.getValue("ROB-STAGE").matches)

        vm.clearFilter()
        val cleared = vm.state.awaitState { !it.saved.filter.isActive }
        assertEquals(MapFilter(), cleared.saved.filter)
        assertEquals(before.facts, cleared.facts)
        assertTrue(cleared.facts.values.all { it.matches })
        assertTrue(cleared.resultIds.isEmpty())
        assertEquals(before.selected, cleared.selected)
    }

    @Test fun resetEmitsCameraEventAndPreservesFilterSelectionAndPlan() = runTest {
        plan.add("ROB-02", PlanItemKind.BOOTH)
        val vm = openMap()
        vm.onCanvasTap("ROB-01")
        vm.toggleZone("ROBOTICS")
        val before = vm.state.awaitState { it.saved.filter.isActive && it.selected?.id == "ROB-01" }
        vm.resetView()
        assertEquals(MapEvent.ResetView, vm.eventFlow.first())
        // Wait for a new map state to observe any state mutations made by resetView.
        vm.setTime(1, MORNING + 1)
        val after = vm.state.awaitState { it.minute == MORNING + 1 }
        assertEquals(before.saved, after.saved)
        assertEquals(before.plan, after.plan)
    }

    @Test fun newModelRestoresMapControlsAndCameraFromTheSameHandle() = runTest {
        val handle = SavedStateHandle()
        val vm = openMap(handle)
        vm.setLevel(2)
        vm.onCanvasTap("SUM-HALL")
        vm.setQuery("sum")
        vm.toggleZone("CONFERENCE")
        vm.toggleKind(KindFilter.STAGES)
        vm.toggleStatus(StatusFilter.AVAILABLE)
        vm.setViewMode(ViewMode.PLAN)
        vm.setSheetTab(SheetTab.PLAN)
        vm.setShowRoute(false)
        vm.saveCamera(42f, 81f, 3.5f)
        vm.setSummaryCollapsed(true)
        val expected = MapSavedState(2, "SUM-HALL",
            MapFilter("sum", setOf("CONFERENCE"), setOf(KindFilter.STAGES), setOf(StatusFilter.AVAILABLE)),
            ViewMode.PLAN, SheetTab.PLAN, false, 42f, 81f, 3.5f, summaryCollapsed = true)
        val before = vm.state.awaitState { it.saved == expected }
        vm.viewModelScope.cancel()
        val restored = openMap(handle).state.awaitState()
        assertEquals(before.saved, restored.saved)
        assertEquals(before.selected, restored.selected)
        assertEquals(before.resultIds, restored.resultIds)
    }

    @Test fun boothsCloseAtNineteenHundred() = runTest {
        val vm = openMap()
        val booth = "ROB-01"
        vm.setTime(1, 18 * 60 + 59)
        assertEquals(ObjectStatus.OPEN, vm.state.awaitState { it.minute == 1139 }.facts.getValue(booth).status)
        for (minute in listOf(19 * 60, 19 * 60 + 1)) {
            vm.setTime(1, minute)
            val state = vm.state.awaitState { it.minute == minute }
            assertTrue(venue.objects.filter { it.kind == ObjectKind.BOOTH }.all {
                state.facts.getValue(it.id).status == ObjectStatus.CLOSED
            })
        }
    }

    @Test fun stageIsLiveOnlyDuringItsSession() = runTest {
        val vm = openMap()
        val session = venue.sessions.first { venue.objectById.getValue(it.objectId).kind == ObjectKind.STAGE }
        vm.toggleStatus(StatusFilter.LIVE_NOW)
        for (minute in listOf(session.startMin - 1, session.startMin, session.endMin - 1, session.endMin)) {
            vm.setTime(session.day, minute)
            val state = vm.state.awaitState { it.saved.filter.isActive && it.day == session.day && it.minute == minute }
            val facts = state.facts.getValue(session.objectId)
            assertEquals(minute in session.startMin until session.endMin, facts.live?.id == session.id)
            assertEquals(facts.live != null, session.objectId in state.resultIds)
        }
    }

    @Test fun meetingRoomIsFullDuringItsBusySlot() = runTest {
        val vm = openMap()
        val slot = venue.roomBaselineBusy.first()
        for (minute in listOf(slot.startMin - 1, slot.startMin, slot.endMin - 1, slot.endMin)) {
            vm.setTime(slot.day, minute)
            val state = vm.state.awaitState { it.day == slot.day && it.minute == minute }
            val status = state.facts.getValue(slot.roomId).status
            if (minute in slot.startMin until slot.endMin) assertEquals(ObjectStatus.FULL, status)
            else assertNotEquals(ObjectStatus.FULL, status)
        }
    }
}
