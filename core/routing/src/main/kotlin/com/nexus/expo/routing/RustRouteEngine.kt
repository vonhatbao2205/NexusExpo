package com.nexus.expo.routing

import com.nexus.expo.model.routing.*
import com.nexus.expo.model.venue.NavGraphData
import uniffi.nexus_core.NavEdge as NativeEdge
import uniffi.nexus_core.NavNode as NativeNode
import uniffi.nexus_core.NavNodeKind as NativeKind
import uniffi.nexus_core.RouteCore
import uniffi.nexus_core.RouteOptions as NativeOptions
import uniffi.nexus_core.RoutePath as NativePath
import uniffi.nexus_core.RoutingException
import uniffi.nexus_core.TimedItem as NativeItem
import uniffi.nexus_core.TourRequest as NativeRequest
import uniffi.nexus_core.TourStop as NativeStop

/** Routes against the native venue graph using the packaged UniFFI bindings. */
class RustRouteEngine : RouteEngine {
    private val core = RouteCore()

    override fun load(graph: NavGraphData) {
        val nodes = graph.nodes.map {
            require(it.levelId in 0..255) { "Invalid level ${it.levelId} on node ${it.id}" }
            NativeNode(it.id.toUInt(), it.x, it.y, it.levelId.toUByte(), NativeKind.valueOf(it.kind.name))
        }
        try {
            core.load(nodes, graph.edges.map { NativeEdge(it.a.toUInt(), it.b.toUInt(), it.stepFree) })
        } catch (error: RoutingException.InvalidInput) {
            throw IllegalArgumentException(error.reason, error)
        }
    }

    override fun nearestNode(x: Float, y: Float, levelId: Int): Int? =
        if (levelId in 0..255) core.nearestNode(x, y, levelId.toUByte())?.toInt() else null

    override fun shortestPath(fromNode: Int, toNode: Int, options: RouteOptions): RoutePath? =
        core.shortestPath(fromNode.toUInt(), toNode.toUInt(), NativeOptions(options.stepFree))?.toDomain()

    override fun planTour(request: TourRequest): TourPlan {
        requireValidSpeed(request.walkSpeedMPerMin)
        val plan = core.planTour(NativeRequest(
            request.startNodeId.toUInt(),
            request.stops.map { NativeStop(it.id, it.nodeId.toUInt(), it.dwellMin, it.fixedStartMin, it.fixedEndMin) },
            request.startTimeMin, request.walkSpeedMPerMin, request.optimizeOrder, NativeOptions(request.options.stepFree),
        ))
        return TourPlan(
            plan.orderedStopIds, plan.legs.map { TourLeg(it.fromId, it.toId, it.path.toDomain(), it.walkMin) },
            plan.arrivalMin, plan.totalLengthM, plan.totalWalkMin,
            plan.issues.map { TourIssue(it.stopId, TourIssueKind.valueOf(it.kind.name), it.minutes) },
        )
    }

    override fun detectConflicts(items: List<TimedItem>, walkSpeedMPerMin: Float, minTransferMin: Int): List<ScheduleConflict> {
        requireValidSpeed(walkSpeedMPerMin)
        val nativeItems = items.map { NativeItem(it.id, it.startMin, it.endMin, it.nodeId?.toUInt()) }
        return core.detectConflicts(nativeItems, walkSpeedMPerMin, minTransferMin).map {
            ScheduleConflict(it.firstId, it.secondId, ConflictKind.valueOf(it.kind.name), it.minutes)
        }
    }
}

private fun NativePath.toDomain() =
    RoutePath(nodeIds.map(UInt::toInt), points.map { RoutePoint(it.x, it.y, it.level.toInt()) }, lengthM)
