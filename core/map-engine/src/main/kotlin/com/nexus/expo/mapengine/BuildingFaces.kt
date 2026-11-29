package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Pt
import com.nexus.expo.model.venue.Shape
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Builds surfaces in painter's order. Heights and setbacks are relative to the actual venue footprint. */
internal class BuildingFaces(
    private val projection: Projection,
    private val world: FloatArray,
    private val cx: Float,
    private val cy: Float,
    private val base: Float,
    private val roof: Float,
    private val faces: MutableList<Face>,
) {
    private fun height(t: Float) = base + (roof - base) * t

    fun build(shape: Shape) {
        when (shape) {
            Shape.DOME -> dome()
            Shape.ARENA -> arena()
            Shape.PODIUM -> podium()
            Shape.GALLERY -> {
                val gallery = GalleryRoof(projection, world, base, roof, faces)
                walls(world, base, gallery.eave)
                gallery.build()
            }
            Shape.CYLINDER -> cylinder()
            Shape.BOX -> storey(world, base, roof, FaceRole.TOP)
        }
    }

    private fun storey(outline: FloatArray, bottom: Float, top: Float, role: FaceRole) {
        walls(outline, bottom, top)
        faces += Face(projection.projectPolygon(outline, top), 1f, role)
    }

    private fun walls(outline: FloatArray, bottom: Float, top: Float, role: FaceRole = FaceRole.SIDE, inward: Boolean = false) {
        val lo = projection.projectPolygon(outline, bottom)
        val hi = projection.projectPolygon(outline, top)
        for (i in outline.indices step 2) {
            val j = (i + 2) % outline.size
            val dx = outline[j] - outline[i]
            val dy = outline[j + 1] - outline[i + 1]
            val shade = if (inward) projection.wallShade(-dx, -dy) else projection.wallShade(dx, dy)
            if (shade == 0f) continue
            faces += Face(floatArrayOf(lo[i], lo[i + 1], lo[j], lo[j + 1], hi[j], hi[j + 1], hi[i], hi[i + 1]), shade, role)
        }
    }

    private fun scaled(outline: FloatArray, scale: Float) = FloatArray(outline.size) { i ->
        val center = if (i % 2 == 0) cx else cy
        center + scale * (outline[i] - center)
    }

    private fun cylinder() {
        val outline = roundedOutline(world)
        walls(outline, base, height(0.18f))
        walls(outline, height(0.18f), height(0.40f), FaceRole.GLASS)
        walls(outline, height(0.40f), height(0.70f))
        walls(outline, height(0.70f), height(0.86f), FaceRole.GLASS)
        storey(outline, height(0.86f), roof, FaceRole.TOP)
    }

    private fun dome() {
        val spring = height(0.18f)
        storey(world, base, spring, FaceRole.CAP)
        val outline = scaled(roundedOutline(world), 0.96f)
        // Seven latitudes of an ellipsoid, truncated at the lantern's flat roof.
        val lastAngle = acos(0.31)
        val rings = Array(8) { row ->
            val angle = lastAngle * row / 7
            val radius = cos(angle).toFloat()
            val z = spring + (roof - spring) * (sin(angle) / sin(lastAngle)).toFloat()
            projection.projectPolygon(scaled(outline, radius), z)
        }
        faces += Face(shellOutline(rings), 1f, FaceRole.SHELL)

        // Each glazing bar is one narrow ribbon following all the visible latitudes.
        val sides = outline.size / 2
        for (bar in 0 until 8) {
            val i = (bar * sides / 8) * 2
            val j = (i + 2) % outline.size
            val first = (0 until rings.lastIndex).firstOrNull { facesViewer(rings[it], rings[it + 1], i) } ?: continue
            val length = rings.size - first
            val ribbon = FloatArray(length * 4)
            for (r in first until rings.size) {
                val ring = rings[r]
                val k = (r - first) * 2
                val back = ribbon.size - 2 - k
                for (axis in 0..1) {
                    val a = ring[i + axis]
                    val d = ring[j + axis] - a
                    ribbon[k + axis] = a + d * 0.44f
                    ribbon[back + axis] = a + d * 0.56f
                }
            }
            faces += Face(ribbon, 1f, FaceRole.RIB)
        }
        faces += Face(rings.last(), 1f, FaceRole.TOP)
    }

    /** A convex shell is opaque. Its projected hull shades all seven bands in one seamless draw. */
    private fun shellOutline(rings: Array<FloatArray>): FloatArray {
        val points = ArrayList<Pt>(rings.size * rings.first().size / 2)
        for (ring in rings) for (i in ring.indices step 2) points += Pt(ring[i], ring[i + 1])
        points.sortWith(compareBy<Pt> { it.x }.thenBy { it.y })

        val hull = ArrayList<Pt>()
        fun append(p: Pt, start: Int) {
            while (hull.size >= start + 2) {
                val a = hull[hull.lastIndex - 1]
                val b = hull.last()
                if ((b.x - a.x) * (p.y - a.y) > (b.y - a.y) * (p.x - a.x)) break
                hull.removeAt(hull.lastIndex)
            }
            hull += p
        }
        for (p in points) append(p, 0)
        val start = hull.lastIndex
        for (i in points.lastIndex - 1 downTo 0) append(points[i], start)
        hull.removeAt(hull.lastIndex)
        return FloatArray(hull.size * 2).also { out ->
            hull.forEachIndexed { i, p -> out[2 * i] = p.x; out[2 * i + 1] = p.y }
        }
    }

    private fun facesViewer(lower: FloatArray, upper: FloatArray, i: Int): Boolean {
        val j = (i + 2) % lower.size
        return (lower[j] - lower[i]) * (upper[i + 1] - lower[i + 1]) >
            (lower[j + 1] - lower[i + 1]) * (upper[i] - lower[i])
    }

    private fun arena() {
        val outline = if (world.size == 8) cutCorners(world, 0.13f) else world
        val radius = (outline.indices step 2).minOf { i ->
            val j = (i + 2) % outline.size
            val dx = outline[j] - outline[i]
            val dy = outline[j + 1] - outline[i + 1]
            abs(dx * (cy - outline[i + 1]) - dy * (cx - outline[i])) / hypot(dx, dy).coerceAtLeast(0.001f)
        }
        // Limit the rake on narrow footprints so even a lifted arena has sightlines over the near bank.
        val bowlDepth = minOf((roof - base) * 0.58f, radius * 0.40f)
        var inner = scaled(outline, 0.43f)
        var z = roof - bowlDepth
        faces += Face(projection.projectPolygon(inner, z), 1f, FaceRole.CAP)
        // Ascending rows occlude the lower ones. The near exterior wall closes the bowl last.
        for (row in 1..4) {
            val nextZ = roof - (4 - row) * bowlDepth / 4f
            walls(inner, z, nextZ, inward = true)
            if (row == 1) storey(scaled(outline, 0.355f), z, nextZ, FaceRole.TOP)
            val outer = scaled(outline, 0.43f + row * 0.1425f)
            val outerRing = projection.projectPolygon(outer, nextZ)
            val innerRing = projection.projectPolygon(inner, nextZ)
            val band = FloatArray(outerRing.size * 2 + 4)
            outerRing.copyInto(band)
            outerRing.copyInto(band, outerRing.size, 0, 2)
            innerRing.copyInto(band, outerRing.size + 2, 0, 2)
            for (i in innerRing.indices step 2) innerRing.copyInto(band, band.size - 2 - i, i, i + 2)
            val shade = if (row % 2 == 1) 0.84f else 1.12f
            faces += Face(band, shade, if (row == 4) FaceRole.CAP else FaceRole.SEAT)
            if (row < 4) {
                for (i in outline.indices step 4) {
                    val j = (i + 2) % outline.size
                    // Four pale stair aisles cut the seating into banks. Keep their width in metres.
                    val length = hypot(outer[j] - outer[i], outer[j + 1] - outer[i + 1])
                    val half = (0.42f / length.coerceAtLeast(0.01f)).coerceAtMost(0.18f)
                    val aisle = FloatArray(8)
                    for (axis in 0..1) {
                        val a = i + axis
                        val b = j + axis
                        val outerSpan = outerRing[b] - outerRing[a]
                        val innerSpan = innerRing[b] - innerRing[a]
                        aisle[axis] = outerRing[a] + outerSpan * (0.5f - half)
                        aisle[2 + axis] = outerRing[a] + outerSpan * (0.5f + half)
                        aisle[4 + axis] = innerRing[a] + innerSpan * (0.5f + half)
                        aisle[6 + axis] = innerRing[a] + innerSpan * (0.5f - half)
                    }
                    faces += Face(aisle, 1f, FaceRole.AISLE)
                }
            }
            inner = outer
            z = nextZ
        }
        walls(outline, base, roof)
    }

    private fun podium() {
        // Parallel setbacks preserve the open courtyard of the crescent-shaped amphitheatre.
        var area2 = 0f
        var perimeter = 0f
        val normals = FloatArray(world.size)
        for (i in world.indices step 2) {
            val j = (i + 2) % world.size
            val dx = world[j] - world[i]
            val dy = world[j + 1] - world[i + 1]
            val length = hypot(dx, dy).coerceAtLeast(0.001f)
            area2 += (world[i] - cx) * dy - (world[i + 1] - cy) * dx
            perimeter += length
            normals[i] = -dy / length
            normals[i + 1] = dx / length
        }
        val setback = 0.12f * area2 / perimeter
        var bottom = base
        for (tier in 0..2) {
            val top = height((tier + 1) / 3f)
            val inset = if (tier == 0) world else FloatArray(world.size).also { out ->
                for (i in world.indices step 2) {
                    val prev = (i + world.size - 2) % world.size
                    val dot = normals[prev] * normals[i] + normals[prev + 1] * normals[i + 1]
                    val offset = tier * setback / (1f + dot).coerceAtLeast(0.1f)
                    out[i] = world[i] + (normals[prev] + normals[i]) * offset
                    out[i + 1] = world[i + 1] + (normals[prev + 1] + normals[i + 1]) * offset
                }
            }
            storey(inset, bottom, top, if (tier == 2) FaceRole.TOP else FaceRole.CAP)
            bottom = top
        }
    }

    private fun roundedOutline(points: FloatArray): FloatArray =
        if (points.size < 24) cutCorners(cutCorners(points, 0.25f), 0.25f) else points

    private fun cutCorners(points: FloatArray, fraction: Float) = FloatArray(points.size * 2).also { out ->
        for (i in points.indices step 2) {
            val j = (i + 2) % points.size
            for (axis in 0..1) {
                val delta = (points[j + axis] - points[i + axis]) * fraction
                out[2 * i + axis] = points[i + axis] + delta
                out[2 * i + axis + 2] = points[j + axis] - delta
            }
        }
    }
}

/** A vertical wall facing away contributes no pixels. Lit walls share the same screen-space sun. */
internal fun Projection.wallShade(dx: Float, dy: Float): Float {
    val length = hypot(dx, dy)
    if (length < 0.001f) return 0f
    val nx = dy / length
    val ny = -dx / length
    val facing = rotateNormalY(nx, ny)
    if (facing <= 0.001f) return 0f
    return 0.60f + 0.22f * (-rotateNormalX(nx, ny)).coerceAtLeast(0f) + 0.08f * facing
}
