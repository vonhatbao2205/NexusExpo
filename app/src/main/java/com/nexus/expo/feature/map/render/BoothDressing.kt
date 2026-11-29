package com.nexus.expo.feature.map.render

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.model.venue.ObjectKind
import kotlin.math.abs
import kotlin.math.max

/**
 * The branded look of exhibitor stands, so that each one reads as its exhibitor before anyone taps it:
 *
 * * **Roof decal**: the exhibitor's logo printed on the roof. It always stands upright on screen and is foreshortened
 *   by the tilt, as if painted flat on the roof, whatever the stand's own rotation; it is the largest such rectangle
 *   inside the roof (TOP) polygon, with a margin. By night it sits on a light panel, like a lit sign.
 * * **Fascia**: a band in the brand colour along the top of every visible wall, the header sign of a real stand.
 *
 * Everything is computed from the projected scene when it is rebuilt (level, tilt, selection lift, heights), never
 * per frame: drawing only concatenates a ready matrix and fills ready paths. [pool] must belong to the dressing alone
 * (the scene's own [ScenePaths] rewinds its pool on rebuilds the dressing does not follow).
 */
class BoothDressing(scene: ProjectedScene, pool: PathPool) {
    private val model = scene.model
    private val n = model.objects.size

    /** Brand colour per object (the zone colour when the object has no exhibitor). */
    val brand: Array<Color> = Array(n) { i ->
        val o = model.objects[i]
        o.exhibitorId?.let { model.venue.exhibitorById[it]?.brandColor }?.let(::hexColor) ?: Color.Unspecified
    }

    /** True for objects that are dressed: stands and pavilions run by an exhibitor. */
    val dressed: BooleanArray = BooleanArray(n) { i ->
        val o = model.objects[i]
        (o.kind == ObjectKind.BOOTH || o.kind == ObjectKind.PAVILION) && brand[i] != Color.Unspecified
    }

    /** Maps the unit square (0..1, 0..1) onto the roof decal in scene space, or null when the roof has none. */
    private val decal = arrayOfNulls<Matrix>(n)

    /** Side of the decal in scene units, so the drawing can skip decals too small to read at the current zoom. */
    val decalSize = FloatArray(n)

    /** Scene point just below the decal: where the stand's label sits, on the front of the stand. */
    val labelX = FloatArray(n)
    val labelY = FloatArray(n)

    /** Fascia band per scene item and face (null where the face is not a dressed wall). */
    val fascia: Array<Array<Path?>?> = arrayOfNulls(scene.items.size)

    init {
        pool.reset()
        // A square printed flat on the roof and kept upright on screen projects to a screen-aligned rectangle whose
        // height is its width times cos(tilt); this holds for every roof shape, so the decal is fitted to the actual
        // TOP polygon (a gallery's pitched bay, a podium's deck, a dome's lantern) rather than to the footprint.
        val aspect = scene.projection.cosTilt
        for (idx in scene.items.indices) {
            val item = scene.items[idx]
            val k = item.objectIndex
            if (k < 0 || !dressed[k]) continue
            val top = item.faces.firstOrNull { it.role == FaceRole.TOP } ?: continue
            val pts = top.points
            val count = pts.size / 2
            var cx = 0f; var cy = 0f
            for (j in 0 until count) { cx += pts[j * 2]; cy += pts[j * 2 + 1] }
            cx /= count; cy /= count
            val half = largestInscribed(pts, cx, cy, aspect) * DECAL_FILL
            if (half > MIN_HALF) {
                val m = Matrix()
                m.setRectToRect(UNIT, RectF(cx - half, cy - half * aspect, cx + half, cy + half * aspect), Matrix.ScaleToFit.FILL)
                decal[k] = m
                decalSize[k] = half * 2f
                labelX[k] = cx
                labelY[k] = cy + half * aspect
            } else {
                labelX[k] = item.anchorX
                labelY[k] = item.anchorY
            }

            // Fascia: the top part of each visible wall. Walls are (bottom a, bottom b, top b, top a).
            val o = model.objects[k]
            val share = (FASCIA_M / o.height.coerceAtLeast(1f)).coerceIn(0.14f, 0.34f)
            val bands = arrayOfNulls<Path>(item.faces.size)
            for (f in item.faces.indices) {
                val face = item.faces[f]
                if (face.role != FaceRole.SIDE || face.points.size != 8) continue
                val q = face.points
                bands[f] = pool.obtain().apply {
                    moveTo(q[6], q[7])
                    lineTo(q[4], q[5])
                    lineTo(q[4] + (q[2] - q[4]) * share, q[5] + (q[3] - q[5]) * share)
                    lineTo(q[6] + (q[0] - q[6]) * share, q[7] + (q[1] - q[7]) * share)
                    close()
                }
            }
            fascia[idx] = bands
        }
    }

    /** Fill colour of the fascia on a wall of [shade]; lit and a little brighter by night. */
    fun fasciaColor(k: Int, shade: Float, night: Float): Color {
        val lit = lerp(brand[k], Color.White, 0.12f * night)
        return lerp(lit.shade(shade), lit, night * 0.6f)
    }

    /** True when object [k] has a roof decal at least [minSceneSize] scene units wide. */
    fun showsDecal(k: Int, minSceneSize: Float): Boolean = decal[k] != null && decalSize[k] >= minSceneSize

    /**
     * Draws the roof decal of object [k] in scene space, under the camera transform. [plate] is the panel behind the
     * logo: faint by day on a light roof, a lit sign by night.
     */
    fun drawDecal(scope: DrawScope, k: Int, logo: ImageBitmap, alpha: Float, plate: Color) {
        val m = decal[k] ?: return
        if (alpha <= 0.01f) return
        val bmp = logo.asAndroidBitmap()
        scope.drawIntoCanvas { c ->
            val nc = c.nativeCanvas
            nc.save()
            nc.concat(m)
            if (plate.alpha > 0f) {
                platePaint.color = plate.copy(alpha = plate.alpha * alpha).toArgb()
                nc.drawRoundRect(PLATE, PLATE_CORNER, PLATE_CORNER, platePaint)
            }
            // the bitmap is drawn into the unit square, inset so the mark breathes inside its panel
            nc.translate(LOGO_INSET, LOGO_INSET)
            nc.scale((1f - 2 * LOGO_INSET) / bmp.width, (1f - 2 * LOGO_INSET) / bmp.height)
            logoPaint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
            nc.drawBitmap(bmp, 0f, 0f, logoPaint)
            nc.restore()
        }
    }

    /** Half-width of the largest rectangle (height = width × [aspect]) centred on (cx, cy) inside [poly]. */
    private fun largestInscribed(poly: FloatArray, cx: Float, cy: Float, aspect: Float): Float {
        if (!inside(poly, cx, cy)) return 0f
        var lo = 0f
        var hi = 0f
        var j = 0
        while (j < poly.size - 1) { hi = max(hi, max(abs(poly[j] - cx), abs(poly[j + 1] - cy) / aspect.coerceAtLeast(0.05f))); j += 2 }
        repeat(18) {
            val h = (lo + hi) / 2f
            val v = h * aspect
            if (inside(poly, cx - h, cy - v) && inside(poly, cx + h, cy - v) && inside(poly, cx + h, cy + v) &&
                inside(poly, cx - h, cy + v) && inside(poly, cx, cy - v) && inside(poly, cx, cy + v)) lo = h else hi = h
        }
        return lo
    }

    /** Even-odd point-in-polygon test on a flat (x0, y0, x1, y1, ...) polygon. */
    private fun inside(poly: FloatArray, x: Float, y: Float): Boolean {
        val count = poly.size / 2
        var c = false
        var j = count - 1
        for (i in 0 until count) {
            val xi = poly[i * 2]; val yi = poly[i * 2 + 1]
            val xj = poly[j * 2]; val yj = poly[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    private val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private companion object {
        /** Share of the largest inscribed rectangle the decal takes (the rest is margin for fascia and label). */
        const val DECAL_FILL = 0.82f
        /** Height of the fascia band in metres. */
        const val FASCIA_M = 0.9f
        const val LOGO_INSET = 0.09f
        const val PLATE_CORNER = 0.22f
        /** Smallest decal half-width worth keeping, in scene units (metres on screen-x). */
        const val MIN_HALF = 0.4f
        val PLATE = RectF(0f, 0f, 1f, 1f)
        val UNIT = RectF(0f, 0f, 1f, 1f)
    }
}
