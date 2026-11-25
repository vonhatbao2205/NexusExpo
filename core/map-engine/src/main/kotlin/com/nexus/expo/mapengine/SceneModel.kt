package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Decor
import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.Shape
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.VenueObject

/**
 * World-space geometry of one level, prepared once per (venue, level) and independent of how it is
 * drawn. Coordinates are flattened into [FloatArray]s (x0, y0, x1, y1, …) so that projecting them
 * never allocates per point.
 */
class SceneModel(val venue: Venue, val levelId: Int) {

    val level = venue.levels.first { it.id == levelId }
    val pivotX: Float = level.bounds.centerX
    val pivotY: Float = level.bounds.centerY

    /** Interactive objects of this level, in data order. Index = position in this list. */
    val objects: List<VenueObject> = venue.objectsOnLevel(levelId)
    val indexById: Map<String, Int> = objects.withIndex().associate { (i, o) -> o.id to i }
    val footprints: Array<FloatArray> = Array(objects.size) { i -> flatten(objects[i].footprint.map { it.x to it.y }) }

    /** Scenery grouped by how it is drawn. */
    val ground: List<PreparedDecor>
    val volumes: List<PreparedDecor>    // extruded scenery that must be depth-sorted with objects
    val overlays: List<PreparedDecor>   // lines drawn on top of the floor (track, roof lines, screens)

    init {
        val g = ArrayList<PreparedDecor>()
        val v = ArrayList<PreparedDecor>()
        val o = ArrayList<PreparedDecor>()
        for (d in venue.decor) {
            if (d.levelId != levelId) continue
            val prepared = PreparedDecor(d, flatten(d.points.map { it.x to it.y }))
            when (d.kind) {
                DecorKind.TREE -> v += prepared
                DecorKind.RING -> splitRing(prepared, v)
                DecorKind.TRACK, DecorKind.ROOF, DecorKind.SCREEN -> if (d.kind == DecorKind.ROOF && d.points.size > 2) g += prepared else o += prepared
                else -> g += prepared
            }
        }
        g.sortBy { GROUND_ORDER.indexOf(it.decor.kind).let { i -> if (i < 0) 99 else i } }
        ground = g
        volumes = v
        overlays = o
    }

    /** Level-1 halls drawn faintly under the upper level for orientation. */
    val ghostFloors: List<PreparedDecor> =
        if (levelId == 1) emptyList()
        else venue.decor.filter { it.levelId == 1 && (it.kind == DecorKind.FLOOR || it.kind == DecorKind.SITE) }
            .map { PreparedDecor(it, flatten(it.points.map { p -> p.x to p.y })) }

    fun shapeOf(i: Int): Shape = objects[i].shape

    private fun splitRing(ring: PreparedDecor, into: MutableList<PreparedDecor>) {
        // The ring canopy is an annulus: split it into sectors so each part can be depth-sorted
        // against the buildings around it (front half over them, back half behind them).
        val pts = ring.decor.points
        val half = pts.size / 2
        val outer = pts.subList(0, half)
        val inner = pts.subList(half, pts.size).reversed()
        val step = 3
        var i = 0
        while (i < half - 1) {
            val j = minOf(i + step, half - 1)
            val sector = ArrayList<Pair<Float, Float>>()
            for (k in i..j) sector += outer[k].x to outer[k].y
            for (k in j downTo i) sector += inner[k].x to inner[k].y
            into += PreparedDecor(ring.decor, flatten(sector), baseZ = RING_BASE_Z)
            i = j
        }
    }

    companion object {
        const val RING_BASE_Z = 6.5f
        private val GROUND_ORDER = listOf(
            DecorKind.SITE, DecorKind.LAWN, DecorKind.WATER, DecorKind.PLAZA, DecorKind.CORRIDOR,
            DecorKind.FLOOR, DecorKind.BRIDGE, DecorKind.ROOF, DecorKind.WALL,
        )

        fun flatten(points: List<Pair<Float, Float>>): FloatArray {
            val out = FloatArray(points.size * 2)
            points.forEachIndexed { i, (x, y) -> out[i * 2] = x; out[i * 2 + 1] = y }
            return out
        }
    }
}

class PreparedDecor(val decor: Decor, val world: FloatArray, val baseZ: Float = 0f) {
    val kind: DecorKind get() = decor.kind
}
