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

    /**
     * Every level rotates and tilts around the same pivot (the centre of all level bounds), so a world
     * point projects to the same scene point on each level: the camera can stay put while the floors
     * cross-fade during a level switch, and the ghost of the floor below lines up with the floor above.
     */
    val pivotX: Float = venue.levels.let { ls -> (ls.minOf { it.bounds.left } + ls.maxOf { it.bounds.right }) / 2f }
    val pivotY: Float = venue.levels.let { ls -> (ls.minOf { it.bounds.top } + ls.maxOf { it.bounds.bottom }) / 2f }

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
            when (d.kind) {
                DecorKind.TREE -> g += PreparedDecor(d, circle(d.points.first().x, d.points.first().y, d.radius))
                DecorKind.RING -> splitRing(PreparedDecor(d, flatten(d.points.map { it.x to it.y })), v)
                DecorKind.TRACK, DecorKind.SCREEN -> o += PreparedDecor(d, flatten(d.points.map { it.x to it.y }))
                DecorKind.ROOF -> (if (d.points.size > 2) g else o) += PreparedDecor(d, flatten(d.points.map { it.x to it.y }))
                else -> g += PreparedDecor(d, flatten(d.points.map { it.x to it.y }))
            }
        }
        g.sortBy { groundLayer(it.decor) }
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
        /** Underside of the Ring's timber rim; its top is the Summit Level deck. */
        const val RING_BASE_Z = 7.0f

        /**
         * Painter's order of flat scenery: the grounds, outdoor plazas, hall floors, walkways and deck parts, then
         * the scenery that sits *inside* a hall (plazas, garden, water), then planters and garden trees on top.
         */
        fun groundLayer(d: Decor): Int = when (d.kind) {
            DecorKind.SITE -> 0
            DecorKind.PLAZA -> if (d.zoneId == null) 1 else 5
            DecorKind.FLOOR -> 2
            DecorKind.CORRIDOR -> 3
            DecorKind.BRIDGE -> 4
            DecorKind.LAWN -> 6
            DecorKind.WATER -> 7
            DecorKind.PLANTER -> 8
            DecorKind.TREE -> 9
            DecorKind.ROOF -> 10
            else -> 11
        }

        /** A garden tree drawn flat: a 14-sided disc in world metres. */
        fun circle(cx: Float, cy: Float, r: Float, n: Int = 14): FloatArray = FloatArray(n * 2).also { out ->
            for (k in 0 until n) {
                val a = 2.0 * Math.PI * k / n
                out[k * 2] = cx + r * kotlin.math.cos(a).toFloat()
                out[k * 2 + 1] = cy + r * kotlin.math.sin(a).toFloat()
            }
        }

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
