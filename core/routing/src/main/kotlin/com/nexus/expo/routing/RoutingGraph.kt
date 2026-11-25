package com.nexus.expo.routing

import com.nexus.expo.model.routing.RoutePath
import com.nexus.expo.model.routing.RoutePoint
import com.nexus.expo.model.venue.NavGraphData
import com.nexus.expo.model.venue.NavNode
import com.nexus.expo.model.venue.NavNodeKind
import java.util.PriorityQueue
import java.util.TreeMap
import kotlin.math.floor
import kotlin.math.hypot

private typealias GridRow = TreeMap<Int, MutableList<Int>>

/** Immutable venue snapshot. All search state belongs to the calling query. */
internal class RoutingGraph(data: NavGraphData) {
    private val nodes = data.nodes.toList()
    private val indices = HashMap<Int, Int>()
    private val floors = HashMap<Int, TreeMap<Int, GridRow>>()
    private val edges = Array(nodes.size) { mutableListOf<Link>() }
    private var heuristicScale = 1.0

    private data class Link(val to: Int, val cost: Double, val stepFree: Boolean)
    private data class Entry(val node: Int, val distance: Double, val estimate: Double)

    init {
        nodes.forEachIndexed { index, node ->
            require(node.levelId in 0..255 && node.x.isFinite() && node.y.isFinite()) { "Invalid node ${node.id}" }
            require(indices.put(node.id, index) == null) { "Duplicate node ${node.id}" }
            floors.getOrPut(node.levelId) { TreeMap() }
                .getOrPut(cell(node.y.toDouble())) { TreeMap() }
                .getOrPut(cell(node.x.toDouble())) { mutableListOf() }.add(index)
        }
        for (edge in data.edges) {
            val a = requireNotNull(indices[edge.a]) { "Unknown endpoint ${edge.a}" }
            val b = requireNotNull(indices[edge.b]) { "Unknown endpoint ${edge.b}" }
            val left = nodes[a]
            val right = nodes[b]
            val span = horizontal(left, right)
            val cost = when {
                left.levelId == right.levelId -> span
                left.kind == NavNodeKind.ELEVATOR || right.kind == NavNodeKind.ELEVATOR -> 25.0
                left.kind == NavNodeKind.ESCALATOR || right.kind == NavNodeKind.ESCALATOR -> 15.0
                else -> 20.0
            }
            // Keep the Euclidean heuristic admissible when connector landings are offset.
            if (cost < span) heuristicScale = minOf(heuristicScale, cost / span)
            edges[a].add(Link(b, cost, edge.stepFree))
            edges[b].add(Link(a, cost, edge.stepFree))
        }
    }

    private fun cell(value: Double) = floor(value / 16.0).toInt()

    private fun horizontal(a: NavNode, b: NavNode) =
        hypot(a.x.toDouble() - b.x, a.y.toDouble() - b.y)

    private fun <T> nearby(map: TreeMap<Int, T>, key: Int): T =
        (map.ceilingEntry(key) ?: map.lastEntry()).value

    fun nearest(x: Float, y: Float, level: Int): Int? {
        val rows = floors[level] ?: return null
        if (!x.isFinite() || !y.isFinite()) return null
        fun distance(node: NavNode) = hypot(x.toDouble() - node.x, y.toDouble() - node.y)
        val seed = nodes[nearby(nearby(rows, cell(y.toDouble())), cell(x.toDouble())).first()]
        var bestId = seed.id
        var radius = distance(seed)
        for (row in rows.subMap(cell(y - radius), true, cell(y + radius), true).values) {
            for (bucket in row.subMap(cell(x - radius), true, cell(x + radius), true).values) {
                for (index in bucket) {
                    val node = nodes[index]
                    val d = distance(node)
                    if (d < radius || (d == radius && node.id.toUInt() < bestId.toUInt())) {
                        bestId = node.id
                        radius = d
                    }
                }
            }
        }
        return bestId
    }

    inner class SearchTree(private val distances: DoubleArray, private val parents: IntArray) {
        fun distance(to: Int) = indices[to]?.let { distances[it] } ?: Double.POSITIVE_INFINITY

        fun path(to: Int): RoutePath? {
            val length = distance(to)
            if (!length.isFinite()) return null
            val ids = mutableListOf<Int>()
            val points = mutableListOf<RoutePoint>()
            var index = indices.getValue(to)
            while (index >= 0) {
                val node = nodes[index]
                ids.add(node.id)
                points.add(RoutePoint(node.x, node.y, node.levelId))
                index = parents[index]
            }
            ids.reverse()
            points.reverse()
            return RoutePath(ids, points, length.toFloat())
        }
    }

    fun shortestPath(from: Int, to: Int, stepFree: Boolean): RoutePath? =
        indices[to]?.let { search(from, stepFree, it).path(to) }

    fun search(from: Int, stepFree: Boolean, targetIndex: Int? = null): SearchTree {
        val distances = DoubleArray(nodes.size) { Double.POSITIVE_INFINITY }
        val parents = IntArray(nodes.size) { -1 }
        val tree = SearchTree(distances, parents)
        val start = indices[from] ?: return tree
        val queue = PriorityQueue(compareBy(Entry::estimate, Entry::node))
        distances[start] = 0.0
        queue.add(Entry(start, 0.0, 0.0))
        while (queue.isNotEmpty()) {
            val entry = queue.remove()
            if (entry.distance > distances[entry.node]) continue
            if (entry.node == targetIndex) break
            for (edge in edges[entry.node]) {
                if (stepFree && !edge.stepFree) continue
                val distance = entry.distance + edge.cost
                if (distance < distances[edge.to]) {
                    distances[edge.to] = distance
                    parents[edge.to] = entry.node
                    val heuristic = targetIndex?.let { horizontal(nodes[edge.to], nodes[it]) * heuristicScale } ?: 0.0
                    queue.add(Entry(edge.to, distance, distance + heuristic))
                }
            }
        }
        return tree
    }
}
