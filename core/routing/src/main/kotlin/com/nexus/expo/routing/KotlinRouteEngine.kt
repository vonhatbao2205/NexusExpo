package com.nexus.expo.routing

import com.nexus.expo.model.routing.*
import com.nexus.expo.model.venue.NavGraphData

/** Thread-safe JVM routing engine for devices where the native library is unavailable. */
class KotlinRouteEngine : RouteEngine {
    @Volatile private var graph = RoutingGraph(NavGraphData(emptyList(), emptyList()))

    override fun load(graph: NavGraphData) {
        this.graph = RoutingGraph(graph)
    }

    override fun nearestNode(x: Float, y: Float, levelId: Int) = graph.nearest(x, y, levelId)

    override fun shortestPath(fromNode: Int, toNode: Int, options: RouteOptions) =
        graph.shortestPath(fromNode, toNode, options.stepFree)

    override fun planTour(request: TourRequest): TourPlan {
        requireValidSpeed(request.walkSpeedMPerMin)
        return TourPlanner(graph, request).plan()
    }

    override fun detectConflicts(items: List<TimedItem>, walkSpeedMPerMin: Float, minTransferMin: Int): List<ScheduleConflict> {
        requireValidSpeed(walkSpeedMPerMin)
        val snapshot = graph
        val trees = HashMap<Int, RoutingGraph.SearchTree>()
        val sorted = items.sortedBy { it.startMin }
        return buildList {
            for ((i, first) in sorted.withIndex()) {
                for (j in i + 1 until sorted.size) {
                    val second = sorted[j]
                    if (second.startMin >= first.endMin) break
                    val overlap = minOf(first.endMin, second.endMin).toLong() - second.startMin
                    if (overlap > 0) {
                        add(ScheduleConflict(first.id, second.id, ConflictKind.OVERLAP, overlap.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()))
                    }
                }
                val second = sorted.getOrNull(i + 1) ?: break
                val gap = second.startMin.toDouble() - first.endMin
                if (gap < 0) continue
                val a = first.nodeId
                val b = second.nodeId
                val walk = if (a != null && b != null) {
                    trees.getOrPut(a) { snapshot.search(a, false) }.distance(b) / walkSpeedMPerMin
                } else 0.0
                val shortfall = arrivalMinute(maxOf(walk, minTransferMin.toDouble()) - gap)
                if (shortfall > 0) {
                    add(ScheduleConflict(first.id, second.id, ConflictKind.TIGHT_TRANSFER, shortfall.toInt()))
                }
            }
        }
    }
}

internal fun requireValidSpeed(speed: Float) {
    require(speed.isFinite() && speed > 0) { "Walking speed must be finite and positive" }
}
