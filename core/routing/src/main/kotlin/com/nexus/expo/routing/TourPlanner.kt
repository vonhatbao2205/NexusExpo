package com.nexus.expo.routing

import com.nexus.expo.model.routing.*
import kotlin.math.ceil

// Ignore sub-microsecond roundoff accumulated across fractional walking legs.
private const val MINUTE_EPSILON = 1e-9

internal fun arrivalMinute(time: Double) = ceil(time - MINUTE_EPSILON)

/** Pairwise costs and predecessors are computed once per distinct source for this request. */
internal class TourPlanner(graph: RoutingGraph, private val request: TourRequest) {
    private val trees = (request.stops.map { it.nodeId } + request.startNodeId).distinct()
        .associateWith { graph.search(it, request.options.stepFree) }
    private val speed = request.walkSpeedMPerMin.toDouble()

    private fun distance(from: Int, to: Int) = trees.getValue(from).distance(to)

    private fun departure(stop: TourStop, arrival: Double): Double {
        val dwell = stop.dwellMin.coerceAtLeast(0)
        val start = stop.fixedStartMin?.toDouble() ?: return arrival + dwell
        return maxOf(arrival, start, stop.fixedEndMin?.toDouble() ?: (start + dwell))
    }

    private class Segment(
        val start: Int,
        val anchor: TourStop?,
        var slack: Double,
        val visits: MutableList<TourStop> = mutableListOf(),
    ) {
        fun before(index: Int) = visits.getOrNull(index - 1)?.nodeId ?: start
        fun after(index: Int) = (visits.getOrNull(index) ?: anchor)?.nodeId
    }

    private data class Insertion(
        val segment: Segment, val pendingIndex: Int, val position: Int,
        val extraLength: Double, val minutes: Double,
    )

    private fun improve(segment: Segment) {
        val visits = segment.visits
        while (true) {
            var best: IntRange? = null
            var saving = 1e-8
            for (i in visits.indices) {
                for (j in i + 1 until visits.size) {
                    val left = segment.before(i)
                    val first = visits[i].nodeId
                    val last = visits[j].nodeId
                    val gain = distance(left, first) - distance(left, last) +
                        (segment.after(j + 1)?.let { distance(last, it) - distance(first, it) } ?: 0.0)
                    if (gain > saving) {
                        saving = gain
                        best = i..j
                    }
                }
            }
            val range = best ?: return
            visits.subList(range.first, range.last + 1).reverse()
        }
    }

    private fun optimize(): List<TourStop> {
        val anchors = request.stops.filter { it.fixedStartMin != null }.sortedBy { it.fixedStartMin }
        val segments = mutableListOf<Segment>()
        var time = request.startTimeMin.toDouble()
        var node = request.startNodeId
        for (anchor in anchors) {
            val arrival = time + distance(node, anchor.nodeId) / speed
            segments.add(Segment(node, anchor, requireNotNull(anchor.fixedStartMin) - arrival))
            if (arrival.isFinite()) {
                node = anchor.nodeId
                time = departure(anchor, arrival)
            }
        }
        segments.add(Segment(node, null, Double.POSITIVE_INFINITY))
        val (reachable, unreachable) = request.stops.filter { it.fixedStartMin == null }
            .partition { distance(request.startNodeId, it.nodeId).isFinite() }
        val pending = reachable.toMutableList()
        while (pending.isNotEmpty()) {
            var choice: Insertion? = null
            for (segment in segments) {
                if (segment.anchor == null && choice != null) break
                if (segment.slack < -MINUTE_EPSILON) continue
                for ((index, stop) in pending.withIndex()) {
                    for (at in 0..segment.visits.size) {
                        val left = segment.before(at)
                        val extra = (distance(left, stop.nodeId) + (segment.after(at)?.let {
                            distance(stop.nodeId, it) - distance(left, it)
                        } ?: 0.0)).coerceAtLeast(0.0)
                        val minutes = extra / speed + stop.dwellMin.coerceAtLeast(0)
                        if (minutes <= segment.slack + MINUTE_EPSILON && (choice == null || extra < choice.extraLength)) {
                            choice = Insertion(segment, index, at, extra, minutes)
                        }
                    }
                }
            }
            val insertion = checkNotNull(choice) { "Reachable stops fit in the open tail" }
            insertion.segment.visits.add(insertion.position, pending.removeAt(insertion.pendingIndex))
            insertion.segment.slack -= insertion.minutes
        }
        return buildList {
            for (segment in segments) {
                improve(segment)
                addAll(segment.visits)
                segment.anchor?.let { add(it) }
            }
            addAll(unreachable)
        }
    }

    fun plan(): TourPlan {
        val ordered = if (request.optimizeOrder) optimize() else request.stops
        val legs = mutableListOf<TourLeg>()
        val issues = mutableListOf<TourIssue>()
        val arrivals = mutableMapOf<String, Int>()
        var time = request.startTimeMin.toDouble()
        var node = request.startNodeId
        var previous: String? = null
        var length = 0.0
        for (stop in ordered) {
            val path = trees.getValue(node).path(stop.nodeId)
            if (path == null) {
                issues.add(TourIssue(stop.id, TourIssueKind.UNREACHABLE, 0))
                continue
            }
            val meters = distance(node, stop.nodeId)
            val walk = meters / speed
            length += meters
            time += walk
            val arrival = arrivalMinute(time)
            arrivals[stop.id] = arrival.toInt()
            val start = stop.fixedStartMin
            if (start != null && arrival > start) {
                issues.add(TourIssue(stop.id, TourIssueKind.LATE_ARRIVAL, (arrival - start).toInt()))
            }
            legs.add(TourLeg(previous, stop.id, path, walk.toFloat()))
            time = departure(stop, time)
            previous = stop.id
            node = stop.nodeId
        }
        return TourPlan(ordered.map { it.id }, legs, arrivals, length.toFloat(), (length / speed).toFloat(), issues)
    }
}
