package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.Shape
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** One flat polygon in scene space with a brightness factor (1 = lit top face). */
class Face(val points: FloatArray, val shade: Float, val role: FaceRole)

enum class FaceRole { TOP, SIDE, CAP, SHADOW }

/** An object (or a piece of extruded scenery) after projection. */
class ProjectedItem(
    /** ≥ 0: index into [SceneModel.objects]; < 0: scenery. */
    val objectIndex: Int,
    val decor: PreparedDecor?,
    val faces: List<Face>,
    /** Silhouette polygons used for hit-testing (top face + visible sides). */
    val hitPolygons: List<FloatArray>,
    val bounds: SceneRect,
    val depth: Float,
    /** Scene position of the label anchor (centre of the top face). */
    val anchorX: Float,
    val anchorY: Float,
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
        ground = model.ground.map { it to projectFlat(it.world, 0f) }
        ghost = model.ghostFloors.map { it to projectFlat(it.world, -model.level.elevation) }
        overlays = model.overlays.map { it to projectFlat(it.world, 0.05f) }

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
            list += when (d.kind) {
                DecorKind.TREE -> tree(d)
                else -> extrude(-1, d, d.world, d.baseZ, d.baseZ + d.decor.height.coerceAtLeast(0.5f) - d.baseZ + 2.5f, Shape.BOX)
            }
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

    private fun projectFlat(world: FloatArray, z: Float): FloatArray {
        val out = FloatArray(world.size)
        var k = 0
        while (k < world.size) {
            out[k] = projection.sceneX(world[k], world[k + 1])
            out[k + 1] = projection.sceneY(world[k], world[k + 1], z)
            k += 2
        }
        return out
    }

    private fun extrude(index: Int, decor: PreparedDecor?, world: FloatArray, z0: Float, z1: Float, shape: Shape): ProjectedItem {
        val n = world.size / 2
        val bodyTop = when (shape) {
            Shape.DOME -> z0 + (z1 - z0) * 0.42f
            else -> z1
        }
        val top = projectFlat(world, bodyTop)
        val faces = ArrayList<Face>(n + 4)
        val hit = ArrayList<FloatArray>(4)
        var cx = 0f; var cy = 0f
        for (k in 0 until n) { cx += world[k * 2]; cy += world[k * 2 + 1] }
        cx /= n; cy /= n

        if (projection.isTilted && z1 - z0 > 0.01f) {
            // soft contact shadow cast toward the lower-right of the scene
            if (z0 == 0f && index >= 0) {
                val shift = (bodyTop * 0.55f).coerceAtMost(9f)
                val shadow = FloatArray(world.size)
                for (k in 0 until n) {
                    shadow[k * 2] = projection.sceneX(world[k * 2], world[k * 2 + 1]) + shift * 0.6f
                    shadow[k * 2 + 1] = projection.sceneY(world[k * 2], world[k * 2 + 1], 0f) + shift * 0.25f
                }
                faces += Face(shadow, 0f, FaceRole.SHADOW)
            }
            // side faces whose outward normal points toward the viewer
            for (k in 0 until n) {
                val ax = world[k * 2]; val ay = world[k * 2 + 1]
                val bx = world[((k + 1) % n) * 2]; val by = world[((k + 1) % n) * 2 + 1]
                val ex = bx - ax; val ey = by - ay
                val len = sqrt(ex * ex + ey * ey)
                if (len < 1e-3f) continue
                val nx = ey / len; val ny = -ex / len          // outward for positive-area polygons
                val facing = projection.rotateNormalY(nx, ny)
                if (facing <= 0.02f) continue
                val side = floatArrayOf(
                    projection.sceneX(ax, ay), projection.sceneY(ax, ay, z0),
                    projection.sceneX(bx, by), projection.sceneY(bx, by, z0),
                    projection.sceneX(bx, by), projection.sceneY(bx, by, bodyTop),
                    projection.sceneX(ax, ay), projection.sceneY(ax, ay, bodyTop),
                )
                // light comes from the upper-left of the screen
                val lx = projection.rotateNormalX(nx, ny)
                val shade = 0.60f + 0.22f * (-lx).coerceAtLeast(0f) + 0.08f * facing
                faces += Face(side, shade, FaceRole.SIDE)
                hit += side
            }
        }
        faces += Face(top, 1f, FaceRole.TOP)
        hit += top
        if (shape == Shape.DOME) {
            // stepped cap: three shrinking rings that read as a dome
            val caps = floatArrayOf(0.86f, 0.64f, 0.36f)
            val heights = floatArrayOf(0.66f, 0.86f, 1f)
            for (c in caps.indices) {
                val ring = FloatArray(world.size)
                val z = z0 + (z1 - z0) * heights[c]
                for (k in 0 until n) {
                    val x = cx + (world[k * 2] - cx) * caps[c]
                    val y = cy + (world[k * 2 + 1] - cy) * caps[c]
                    ring[k * 2] = projection.sceneX(x, y)
                    ring[k * 2 + 1] = projection.sceneY(x, y, z)
                }
                faces += Face(ring, 1.04f + c * 0.04f, FaceRole.CAP)
                hit += ring
            }
        }
        var bounds = boundsOf(top)
        for (f in faces) if (f.role != FaceRole.SHADOW) bounds = bounds.union(boundsOf(f.points))
        // anchor = top-centre (above domes)
        val anchorZ = z1
        return ProjectedItem(
            objectIndex = index, decor = decor, faces = faces, hitPolygons = hit, bounds = bounds,
            depth = projection.depth(cx, cy) + if (decor != null && decor.kind == DecorKind.RING) 0f else 0f,
            anchorX = projection.sceneX(cx, cy), anchorY = projection.sceneY(cx, cy, anchorZ),
        )
    }

    private fun tree(d: PreparedDecor): ProjectedItem {
        val x = d.world[0]; val y = d.world[1]
        val r = d.decor.radius
        val h = d.decor.height
        val canopyZ = if (projection.isTilted) h else 0f
        val ax = projection.sceneX(x, y)
        val ay = projection.sceneY(x, y, canopyZ)
        val baseY = projection.sceneY(x, y, 0f)
        // faces: [shadow ellipse centre+radii], [canopy centre+radius] encoded as tiny arrays
        val faces = listOf(
            Face(floatArrayOf(ax + h * 0.35f, baseY + h * 0.12f, r * 1.05f, r * projection.cosTilt * 1.05f), 0f, FaceRole.SHADOW),
            Face(floatArrayOf(ax, ay, r), 1f, FaceRole.TOP),
        )
        val b = SceneRect(ax - r, ay - r, ax + r, max(baseY, ay + r))
        return ProjectedItem(-1, d, faces, emptyList(), b, projection.depth(x, y), ax, ay)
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
