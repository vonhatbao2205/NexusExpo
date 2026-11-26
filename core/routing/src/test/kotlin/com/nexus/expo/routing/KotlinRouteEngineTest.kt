package com.nexus.expo.routing

import com.nexus.expo.model.routing.*
import com.nexus.expo.model.venue.*
import org.junit.Assert.*
import org.junit.Test

class KotlinRouteEngineTest {
    private val engine = KotlinRouteEngine()

    private fun node(id: Int, x: Int, y: Int = 0) = NavNode(id, x.toFloat(), y.toFloat(), 0)

    private fun loadLine() {
        engine.load(NavGraphData((0..5).map { node(it, it * 10) }, (0..3).map { NavEdge(it, it + 1) }))
    }

    private fun request(vararg stops: TourStop) = TourRequest(0, stops.toList(), 100, 10f)

    @Test fun gridNearestAndShortestPathsMatchGeometry() {
        val nodes = (0 until 108).map { node(it, it % 12 * 20 - 70, it / 12 * 20 - 80) }
        val edges = buildList {
            for (i in nodes.indices) {
                if (i % 12 > 0) add(NavEdge(i - 1, i))
                if (i >= 12) add(NavEdge(i - 12, i))
            }
        }
        engine.load(NavGraphData(nodes, edges))
        for (x in -115..223 step 7) {
            for (y in -125..149 step 11) {
                val expected = nodes.minBy { (it.x - x) * (it.x - x) + (it.y - y) * (it.y - y) }
                assertEquals(expected.id, engine.nearestNode(x.toFloat(), y.toFloat(), 0))
            }
        }
        assertNull(engine.nearestNode(0f, 0f, 1))
        assertNull(engine.nearestNode(Float.NaN, 0f, 0))
        val path = requireNotNull(engine.shortestPath(107, 0))
        assertEquals(380f, path.lengthM, 0f)
        assertEquals(20, path.nodeIds.size)
        assertEquals(20, path.points.size)
        assertEquals(RoutePoint(150f, 80f, 0), path.points.first())
    }

    @Test fun connectorsStepFreeAndDisconnectedNodes() {
        val kinds = listOf(NavNodeKind.STAIRS, NavNodeKind.ELEVATOR, NavNodeKind.ESCALATOR)
        val nodes = (0..5).map { NavNode(it, (it / 2 * 10).toFloat(), 0f, it % 2, kinds[it / 2]) } + node(10, 0)
        engine.load(NavGraphData(nodes, listOf(
            NavEdge(0, 1, false), NavEdge(2, 3), NavEdge(4, 5, false), NavEdge(0, 2), NavEdge(1, 3),
        )))
        for ((a, b, cost) in listOf(Triple(0, 1, 20f), Triple(2, 3, 25f), Triple(5, 4, 15f))) {
            assertEquals(cost, requireNotNull(engine.shortestPath(a, b)).lengthM, 0f)
        }
        val accessible = RouteOptions(stepFree = true)
        val path = requireNotNull(engine.shortestPath(1, 0, accessible))
        assertEquals(listOf(1, 3, 2, 0), path.nodeIds)
        assertEquals(listOf(1, 1, 0, 0), path.points.map { it.levelId })
        assertEquals(45f, path.lengthM, 0f)
        assertEquals(1, engine.nearestNode(0f, 0f, 1))
        for ((a, b) in listOf(4 to 5, 0 to 10, 0 to 999, 999 to 999)) {
            assertNull(engine.shortestPath(a, b, accessible))
        }
        assertEquals(listOf(10), engine.shortestPath(10, 10)?.nodeIds)
        val plan = engine.planTour(request(TourStop("up", 1, 0)).copy(options = accessible))
        assertEquals(45f, plan.totalLengthM, 0f)
    }

    @Test fun offsetLiftCanBeatDirectWalk() {
        engine.load(NavGraphData(
            listOf(node(0, 0), node(1, 100), NavNode(2, 1000f, 0f, 1, NavNodeKind.ELEVATOR)),
            listOf(NavEdge(0, 1), NavEdge(0, 2), NavEdge(2, 1)),
        ))
        assertEquals(listOf(0, 2, 1), engine.shortestPath(0, 1)?.nodeIds)
    }

    @Test fun anchorsAllowOnlyFittingFlexibleVisitsAndIncludeWaiting() {
        loadLine()
        val plan = engine.planTour(request(
            TourStop("late", 4, 0, 114, 120), TourStop("long", 2, 30), TourStop("first", 1, 3),
            TourStop("early", 2, 0, 105, 110), TourStop("middle", 3, 2),
        ))
        assertEquals(listOf("first", "early", "middle", "late", "long"), plan.orderedStopIds)
        assertEquals(mapOf("first" to 101, "early" to 105, "middle" to 111, "late" to 114, "long" to 122), plan.arrivalMin)
        assertEquals(60f, plan.totalLengthM, 0f)
        assertEquals(6f, plan.totalWalkMin, 0f)
        assertEquals(listOf(4, 3, 2), plan.legs.last().path.nodeIds)
        assertTrue(plan.issues.isEmpty())
        val waited = engine.planTour(request(TourStop("early", 1, 0, 110, 125), TourStop("late", 2, 0, 126, 130)))
        assertEquals(mapOf("early" to 101, "late" to 126), waited.arrivalMin)
    }

    @Test fun fixedOrderReportsLateAndContinuesFromLastReachableVisit() {
        loadLine()
        val plan = engine.planTour(request(
            TourStop("missing", 5, 80), TourStop("s", 2, 0, 101, 110),
            TourStop("same", 2, 0), TourStop("older", 1, 0, 100, 101),
        ).copy(optimizeOrder = false, walkSpeedMPerMin = 15f))
        assertEquals(listOf("missing", "s", "same", "older"), plan.orderedStopIds)
        assertEquals(mapOf("s" to 102, "same" to 110, "older" to 111), plan.arrivalMin)
        assertEquals(listOf(
            TourIssue("missing", TourIssueKind.UNREACHABLE, 0), TourIssue("s", TourIssueKind.LATE_ARRIVAL, 1),
            TourIssue("older", TourIssueKind.LATE_ARRIVAL, 11),
        ), plan.issues)
        assertEquals(listOf(null, "s", "same"), plan.legs.map { it.fromId })
        assertEquals(listOf(2), plan.legs[1].path.nodeIds)
        assertEquals(2f, plan.totalWalkMin, 0f)
    }

    @Test fun twoOptImprovesOnCheapestInsertion() {
        val points = listOf(2 to 0, 0 to 7, 2 to 1, 7 to 4, 4 to 3, 0 to 0)
        val edges = points.indices.flatMap { i -> (0 until i).map { j -> NavEdge(i, j) } }
        engine.load(NavGraphData(points.mapIndexed { i, (x, y) -> node(i, x, y) }, edges))
        val stops = (1..5).map { TourStop(it.toString(), it, 0) }
        val plan = engine.planTour(request().copy(stops = stops))
        // Insertion alone gives 2,5,4,3,1 at 19.014 m.
        assertEquals(listOf("5", "2", "4", "3", "1"), plan.orderedStopIds)
        assertEquals(17.842546f, plan.totalLengthM, 0.0001f)
    }

    @Test fun conflictsIncludeNestedOverlapsAndConsecutiveTransferShortfalls() {
        loadLine()
        val items = listOf(TimedItem("d", 22, 25, 0), TimedItem("b", 2, 5), TimedItem("a", 0, 20),
            TimedItem("c", 6, 7), TimedItem("e", 27, 30, 4), TimedItem("f", 32, 35), TimedItem("g", 38, 40))
        assertEquals(listOf(
            ScheduleConflict("a", "b", ConflictKind.OVERLAP, 3), ScheduleConflict("a", "c", ConflictKind.OVERLAP, 1),
            ScheduleConflict("b", "c", ConflictKind.TIGHT_TRANSFER, 2), ScheduleConflict("d", "e", ConflictKind.TIGHT_TRANSFER, 3),
            ScheduleConflict("e", "f", ConflictKind.TIGHT_TRANSFER, 1),
        ), engine.detectConflicts(items, 8f, 3))
        val disconnected = listOf(TimedItem("a", 0, 1, 0), TimedItem("b", 20, 30, 5))
        assertEquals(Int.MAX_VALUE, engine.detectConflicts(disconnected).single().minutes)
    }

    @Test fun invalidReloadPreservesVenueAndInvalidSpeedsAreRejected() {
        loadLine()
        assertThrows(IllegalArgumentException::class.java) { engine.load(NavGraphData(listOf(node(0, 0)), listOf(NavEdge(0, 1)))) }
        assertThrows(IllegalArgumentException::class.java) { engine.load(NavGraphData(listOf(node(0, 0), node(0, 1)), emptyList())) }
        assertEquals(40f, requireNotNull(engine.shortestPath(0, 4)).lengthM, 0f)
        assertThrows(IllegalArgumentException::class.java) { engine.planTour(request().copy(walkSpeedMPerMin = Float.NaN)) }
        assertTrue(engine.planTour(request()).legs.isEmpty())
    }

    @Test fun fractionalLegsReachingAnExactMinuteAreOnTime() {
        engine.load(NavGraphData((0..10).map { node(it, it) }, (0 until 10).map { NavEdge(it, it + 1) }))
        val stops = (1 until 10).map { TourStop(it.toString(), it, 0) } + TourStop("session", 10, 0, 2, 3)
        val plan = engine.planTour(request().copy(stops = stops, startTimeMin = 1, optimizeOrder = false))
        assertEquals(2, plan.arrivalMin["session"])
        assertTrue(plan.issues.isEmpty())
    }

    @Test fun factoryWorksWithoutAndroidNativeLibraries() {
        val selected = RouteEngineFactory.create()
        selected.load(NavGraphData(listOf(node(7, 0)), emptyList()))
        assertEquals(7, selected.nearestNode(2f, -1f, 0))
        assertThrows(IllegalArgumentException::class.java) {
            selected.load(NavGraphData(emptyList(), listOf(NavEdge(0, 1))))
        }
        assertEquals(7, selected.nearestNode(2f, -1f, 0))
    }
}
