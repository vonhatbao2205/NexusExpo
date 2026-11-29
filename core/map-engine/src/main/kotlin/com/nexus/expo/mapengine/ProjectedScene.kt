package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Shape
import kotlin.math.max
import kotlin.math.min

/** One flat polygon in scene space with a brightness factor (1 = lit top face). */
class Face(val points: FloatArray, val shade: Float, val role: FaceRole)

enum class FaceRole { TOP, SIDE, CAP, SHADOW, SHELL, RIB, GLASS, SEAT, AISLE }

/** An object (or a piece of extruded scenery) after projection. */
class ProjectedItem(
    /** ≥ 0: index into [SceneModel.objects]; < 0: scenery. */
    val objectIndex: Int,
    val decor: PreparedDecor?,
    val faces: List<Face>,
    /** Visible building surfaces used for hit-testing. Cast shadows are excluded. */
    val hitPolygons: List<FloatArray>,
    val bounds: SceneRect,
    val depth: Float,
    /** Scene position of the label anchor at roof or rim height. */
    val anchorX: Float,
    val anchorY: Float,
    /** Scene position of the centre of the footprint on the floor (where halos and ripples sit). */
    val floorX: Float,
    val floorY: Float,
)

/**
 * The whole level projected with one [Projection]. Built off the draw path (only when the level,
 * the projection or the lift of the selected object changes) and reused for every frame of
 * pan/zoom, which only changes the [Camera].
 */
class ProjectedScene(
    val model: SceneModel,
    val projection: Projection,
    /** Extra height (metres) applied to individual objects, e.g. the selected booth "lifts". */
    private val liftOf: (Int) -> Float = { 0f },
    /** Height multiplier per object: filtered-out objects flatten, closed booths sink. */
    private val heightScaleOf: (Int) -> Float = { 1f },
) {
    val ground: List<Pair<PreparedDecor, FloatArray>>
    val ghost: List<Pair<PreparedDecor, FloatArray>>
    val overlays: List<Pair<PreparedDecor, FloatArray>>
    /** Painter's-algorithm order: back to front. */
    val items: List<ProjectedItem>
    /** Same items indexed by object index (null for scenery). */
    val objectItems: Array<ProjectedItem?>
    val bounds: SceneRect
    val hitGrid: SpatialGrid

    init {
        ground = model.ground.map { it to projection.projectPolygon(it.world, 0f) }
        ghost = model.ghostFloors.map { it to projection.projectPolygon(it.world, -model.level.elevation) }
        overlays = model.overlays.map { it to projection.projectPolygon(it.world, 0.05f) }

        val list = ArrayList<ProjectedItem>(model.objects.size + model.volumes.size)
        val byObject = arrayOfNulls<ProjectedItem>(model.objects.size)
        for (i in model.objects.indices) {
            val o = model.objects[i]
            val h = (o.height * heightScaleOf(i)).coerceAtLeast(0.15f) + liftOf(i)
            val item = extrude(i, null, model.footprints[i], 0f, h, o.shape)
            list += item
            byObject[i] = item
        }
        for (d in model.volumes) {
            // the Ring rim: a timber fascia from its underside up to just above the deck
            list += extrude(-1, d, d.world, d.baseZ, d.decor.height.coerceAtLeast(d.baseZ + 0.5f) + 0.6f, Shape.BOX)
        }
        list.sortBy { it.depth }
        items = list
        objectItems = byObject

        var b = SceneRect(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for ((_, pts) in ground) b = b.union(boundsOf(pts))
        for (it in items) b = b.union(it.bounds)
        bounds = b
        hitGrid = SpatialGrid(bounds, cell = 24f).also { grid ->
            byObject.forEachIndexed { i, item -> if (item != null) grid.insert(i, item.bounds) }
        }
    }

    private fun extrude(index: Int, decor: PreparedDecor?, world: FloatArray, z0: Float, z1: Float, shape: Shape): ProjectedItem {
        val n = world.size / 2
        var cx = 0f
        var cy = 0f
        for (k in world.indices step 2) {
            cx += world[k]
            cy += world[k + 1]
        }
        cx /= n
        cy /= n

        val faces = ArrayList<Face>(n + 4)
        if (!projection.isTilted || z1 - z0 <= 0.01f) {
            faces += Face(projection.projectPolygon(world, z1), 1f, FaceRole.TOP)
        } else {
            val shadow = projection.projectPolygon(world, 0f)
            val shift = (z1 * 0.5f).coerceAtMost(7f)
            for (k in shadow.indices step 2) {
                shadow[k] += shift * 0.6f
                shadow[k + 1] += shift * 0.25f
            }
            faces += Face(shadow, 0f, FaceRole.SHADOW)
            BuildingFaces(projection, world, cx, cy, z0, z1, faces).build(shape)
        }
        val hit = ArrayList<FloatArray>(faces.size)
        var bounds = boundsOf(faces.first().points)
        for (f in faces) {
            bounds = bounds.union(boundsOf(f.points))
            if (f.role != FaceRole.SHADOW) hit += f.points
        }
        return ProjectedItem(
            objectIndex = index, decor = decor, faces = faces, hitPolygons = hit, bounds = bounds,
            depth = projection.depth(cx, cy),
            anchorX = projection.sceneX(cx, cy), anchorY = projection.sceneY(cx, cy, z1),
            floorX = projection.sceneX(cx, cy), floorY = projection.sceneY(cx, cy, z0),
        )
    }

    companion object {
        fun boundsOf(pts: FloatArray): SceneRect {
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            var k = 0
            while (k < pts.size - 1) {
                l = min(l, pts[k]); r = max(r, pts[k]); t = min(t, pts[k + 1]); b = max(b, pts[k + 1]); k += 2
            }
            return SceneRect(l, t, r, b)
        }
    }
}

internal fun Projection.projectPolygon(world: FloatArray, z: Float): FloatArray {
    val out = FloatArray(world.size)
    var k = 0
    while (k < world.size) {
        out[k] = sceneX(world[k], world[k + 1])
        out[k + 1] = sceneY(world[k], world[k + 1], z)
        k += 2
    }
    return out
}
