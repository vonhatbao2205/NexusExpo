package com.nexus.expo.mapengine

import kotlin.math.sqrt

/**
 * Screen-space tap → object index.
 *
 * 1. The tap is converted to scene space with the inverse camera transform:
 *    `scene = (screen - offset) / scale`.
 * 2. Candidates come from the [SpatialGrid] (cells around the point, radius = touch slop).
 * 3. Exact test: point-in-polygon (even-odd ray casting) against every silhouette polygon of the
 *    object (top face + visible side faces + dome caps). Among direct hits the front-most object
 *    wins (largest depth), which matches what the user sees in 2.5D.
 * 4. If nothing contains the point, the closest object whose silhouette edge lies within the touch
 *    slop is chosen — this makes taps that land just outside a small booth still work.
 */
class HitTester(private val scene: ProjectedScene) {

    fun hitTest(screenX: Float, screenY: Float, camera: Camera, touchSlopPx: Float, isEligible: (Int) -> Boolean = { true }): Int? {
        val sx = camera.toSceneX(screenX)
        val sy = camera.toSceneY(screenY)
        val slop = touchSlopPx / camera.scale
        return hitTestScene(sx, sy, slop, isEligible)
    }

    fun hitTestScene(sx: Float, sy: Float, slop: Float, isEligible: (Int) -> Boolean = { true }): Int? {
        var best: Int? = null
        var bestDepth = -Float.MAX_VALUE
        var nearest: Int? = null
        var nearestDist = Float.MAX_VALUE
        scene.hitGrid.query(sx, sy, slop) { index ->
            if (!isEligible(index)) return@query
            val item = scene.objectItems[index] ?: return@query
            if (!item.bounds.inflate(slop).contains(sx, sy)) return@query
            var inside = false
            for (poly in item.hitPolygons) if (contains(poly, sx, sy)) { inside = true; break }
            if (inside) {
                if (item.depth > bestDepth) { bestDepth = item.depth; best = index }
            } else if (best == null) {
                var d = Float.MAX_VALUE
                for (poly in item.hitPolygons) d = minOf(d, distanceToEdges(poly, sx, sy))
                if (d <= slop && d < nearestDist) { nearestDist = d; nearest = index }
            }
        }
        return best ?: nearest
    }

    companion object {
        /** Even-odd point-in-polygon test on a flat (x0, y0, x1, y1, …) array. */
        fun contains(poly: FloatArray, x: Float, y: Float): Boolean {
            val n = poly.size / 2
            var inside = false
            var j = n - 1
            for (i in 0 until n) {
                val xi = poly[i * 2]; val yi = poly[i * 2 + 1]
                val xj = poly[j * 2]; val yj = poly[j * 2 + 1]
                if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
                j = i
            }
            return inside
        }

        fun distanceToEdges(poly: FloatArray, x: Float, y: Float): Float {
            val n = poly.size / 2
            var best = Float.MAX_VALUE
            for (i in 0 until n) {
                val ax = poly[i * 2]; val ay = poly[i * 2 + 1]
                val bx = poly[((i + 1) % n) * 2]; val by = poly[((i + 1) % n) * 2 + 1]
                best = minOf(best, segmentDistance(x, y, ax, ay, bx, by))
            }
            return best
        }

        private fun segmentDistance(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0f) 0f else (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
            val cx = ax + t * dx - px; val cy = ay + t * dy - py
            return sqrt(cx * cx + cy * cy)
        }
    }
}
