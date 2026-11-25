package com.nexus.expo.model.routing

import com.nexus.expo.model.venue.NavGraphData

data class RouteOptions(val stepFree: Boolean = false)

data class RoutePoint(val x: Float, val y: Float, val levelId: Int)

data class RoutePath(val nodeIds: List<Int>, val points: List<RoutePoint>, val lengthM: Float)

/**
 * A stop in a visit plan. Sessions are anchored in time ([fixedStartMin]..[fixedEndMin]);
 * booths are flexible and only need [dwellMin] minutes somewhere in the day.
 */
data class TourStop(
    val id: String,
    val nodeId: Int,
    val dwellMin: Int,
    val fixedStartMin: Int? = null,
    val fixedEndMin: Int? = null,
)

data class TourRequest(
    val startNodeId: Int,
    val stops: List<TourStop>,
    val startTimeMin: Int,
    val walkSpeedMPerMin: Float = 72f,
    val optimizeOrder: Boolean = true,
    val options: RouteOptions = RouteOptions(),
)

data class TourLeg(val fromId: String?, val toId: String, val path: RoutePath, val walkMin: Float)

enum class TourIssueKind { LATE_ARRIVAL, UNREACHABLE }

data class TourIssue(val stopId: String, val kind: TourIssueKind, val minutes: Int)

data class TourPlan(
    val orderedStopIds: List<String>,
    val legs: List<TourLeg>,
    val arrivalMin: Map<String, Int>,
    val totalLengthM: Float,
    val totalWalkMin: Float,
    val issues: List<TourIssue>,
)

data class TimedItem(val id: String, val startMin: Int, val endMin: Int, val nodeId: Int? = null)

enum class ConflictKind { OVERLAP, TIGHT_TRANSFER }

data class ScheduleConflict(val firstId: String, val secondId: String, val kind: ConflictKind, val minutes: Int)

/**
 * Path-finding + itinerary optimisation. Production implementation is the Rust core
 * (`rust/nexus-core`, loaded through UniFFI/JNA); a pure-Kotlin fallback exists for JVM
 * tests and for devices where the native library cannot be loaded.
 */
interface RouteEngine {
    fun load(graph: NavGraphData)
    fun nearestNode(x: Float, y: Float, levelId: Int): Int?
    fun shortestPath(fromNode: Int, toNode: Int, options: RouteOptions = RouteOptions()): RoutePath?
    fun planTour(request: TourRequest): TourPlan
    fun detectConflicts(items: List<TimedItem>, walkSpeedMPerMin: Float = 72f, minTransferMin: Int = 5): List<ScheduleConflict>
}
