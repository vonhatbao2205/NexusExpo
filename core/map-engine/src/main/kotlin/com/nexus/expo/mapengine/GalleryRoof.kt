package com.nexus.expo.mapengine

/** North-facing roof lights with glazing that wraps the ridge, visible even from the south. */
internal class GalleryRoof(
    private val projection: Projection,
    private val world: FloatArray,
    private val base: Float,
    private val roof: Float,
    private val faces: MutableList<Face>,
) {
    private class Slope(val start: Float, val end: Float, val from: Float, val to: Float, val role: FaceRole)

    private val north = (1 until world.size step 2).minOf { world[it] }
    private val south = (1 until world.size step 2).maxOf { world[it] }
    private val depth = south - north
    private val rise = minOf((roof - base) * 0.30f, depth * 0.17f)
    val eave = roof - rise

    fun build() {
        val slopes = ArrayList<Slope>(9)
        // The broad south bay leaves its full roof exposed for the decal and the status outline.
        val bays = floatArrayOf(0f, 0.18f, 0.36f, 1f)
        for (i in 0..2) {
            val start = north + depth * bays[i]
            val end = north + depth * bays[i + 1]
            val peak = start + (end - start) * 0.22f
            val flashing = start + (end - start) * 0.32f
            val seam = roof - rise * (flashing - peak) / (end - peak)
            slopes += Slope(start, peak, eave, roof, FaceRole.GLASS)
            slopes += Slope(peak, flashing, roof, seam, FaceRole.GLASS)
            slopes += Slope(flashing, end, seam, eave, if (i == 2) FaceRole.TOP else FaceRole.CAP)
        }
        // Along a viewing ray world Y is monotonic, even for a rotated footprint.
        for (i in slopes.indices) {
            val slope = slopes[if (projection.cosPhi >= 0f) i else slopes.lastIndex - i]
            val strip = clipY(clipY(world, slope.start, keepSouth = true), slope.end, keepSouth = false)
            if (strip.size < 6) continue
            val upper = FloatArray(strip.size)
            for (k in strip.indices step 2) {
                val x = strip[k]
                val y = strip[k + 1]
                val t = (y - slope.start) / (slope.end - slope.start)
                upper[k] = projection.sceneX(x, y)
                upper[k + 1] = projection.sceneY(x, y, slope.from + t * (slope.to - slope.from))
            }
            for (k in strip.indices step 2) {
                val j = (k + 2) % strip.size
                val y = strip[k + 1]
                val nextY = strip[j + 1]
                if (y == nextY) continue  // bays meet at the eave, with no cross wall
                val shade = projection.wallShade(strip[j] - strip[k], nextY - y)
                if (shade == 0f) continue
                faces += Face(floatArrayOf(
                    upper[k], projection.sceneY(strip[k], y, eave), upper[j], projection.sceneY(strip[j], nextY, eave),
                    upper[j], upper[j + 1], upper[k], upper[k + 1],
                ), shade, FaceRole.SIDE)
            }
            // The steep north pane disappears behind its ridge as the view tilts.
            val pitch = (slope.to - slope.from) / (slope.end - slope.start)
            val visible = projection.cosTilt > pitch * projection.cosPhi * projection.sinTilt * projection.heightScale
            if (visible || slope.role == FaceRole.TOP) faces += Face(upper, 1f, slope.role)
        }
    }

    private fun clipY(polygon: FloatArray, cut: Float, keepSouth: Boolean): FloatArray {
        val out = FloatArray(polygon.size * 2)
        var count = 0
        for (i in polygon.indices step 2) {
            val j = (i + 2) % polygon.size
            val y = polygon[i + 1]
            val nextY = polygon[j + 1]
            if (if (keepSouth) y >= cut else y <= cut) {
                out[count++] = polygon[i]
                out[count++] = y
            }
            if ((y < cut && nextY > cut) || (y > cut && nextY < cut)) {
                out[count++] = polygon[i] + (cut - y) / (nextY - y) * (polygon[j] - polygon[i])
                out[count++] = cut
            }
        }
        return out.copyOf(count)
    }
}
