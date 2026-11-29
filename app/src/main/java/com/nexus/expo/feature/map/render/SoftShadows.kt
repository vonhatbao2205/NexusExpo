package com.nexus.expo.feature.map.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.ProjectedScene
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Soft contact shadows of a level, rasterised once into an alpha bitmap and drawn as one image.
 *
 * The penumbra is built from overlapping low-opacity outlines of the shadow silhouettes (wide and faint to narrow and
 * dark), batched by opacity so filtered-out objects stay faint. Stroking those large outlines on the GPU on every
 * frame cost more than the whole rest of the map, so they are rasterised off the main thread at [PX_PER_UNIT] pixels
 * per scene unit; a shadow is soft by nature, so the upscaled bitmap looks the same at any zoom.
 */
internal class SoftShadows private constructor(
    private val bitmap: Bitmap,
    private val left: Float,
    private val top: Float,
) {
    private val matrix = Matrix().apply {
        setScale(1f / PX_PER_UNIT, 1f / PX_PER_UNIT)
        postTranslate(left, top)
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Draws the shadows in scene space with [color] at [strength] (0..1). */
    fun draw(scope: DrawScope, color: Color, strength: Float) {
        paint.color = color.toArgb()
        paint.alpha = (255 * strength.coerceIn(0f, 1f)).roundToInt()
        scope.drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, matrix, paint) }
    }

    companion object {
        private const val PX_PER_UNIT = 3f
        private const val MARGIN = 4f
        private val widths = floatArrayOf(2.8f, 2.1f, 1.5f, 0.9f, 0.4f, 0.08f)
        private val weights = floatArrayOf(0.045f, 0.09f, 0.15f, 0.2f, 0.24f, 0.28f)

        /**
         * Rasterises the SHADOW faces of [scene] (call off the main thread). [opacity] is the per-object opacity
         * (filtered-out objects are faint); scenery shadows use 0.8. Returns null for a flat plan (no shadows).
         */
        fun build(scene: ProjectedScene, opacity: FloatArray): SoftShadows? {
            if (!scene.projection.isTilted) return null
            val groups = HashMap<Float, Path>()
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            for (item in scene.items) {
                val face = item.faces.firstOrNull { it.role == FaceRole.SHADOW } ?: continue
                val pts = face.points
                if (pts.size < 6) continue
                val alpha = if (item.objectIndex >= 0) opacity[item.objectIndex] else 0.8f
                val path = groups.getOrPut(alpha) { Path() }
                path.moveTo(pts[0], pts[1])
                var k = 2
                while (k < pts.size - 1) { path.lineTo(pts[k], pts[k + 1]); k += 2 }
                path.close()
                k = 0
                while (k < pts.size - 1) {
                    l = min(l, pts[k]); r = max(r, pts[k]); t = min(t, pts[k + 1]); b = max(b, pts[k + 1]); k += 2
                }
            }
            if (groups.isEmpty()) return null
            l -= MARGIN; t -= MARGIN; r += MARGIN; b += MARGIN
            val w = ceil((r - l) * PX_PER_UNIT).toInt().coerceAtLeast(1)
            val h = ceil((b - t) * PX_PER_UNIT).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
            val canvas = Canvas(bitmap)
            canvas.scale(PX_PER_UNIT, PX_PER_UNIT)
            canvas.translate(-l, -t)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL_AND_STROKE
                strokeJoin = Paint.Join.ROUND
                color = android.graphics.Color.BLACK
            }
            for ((opacityOf, path) in groups) {
                for (i in widths.indices) {
                    paint.strokeWidth = widths[i]
                    paint.alpha = (255 * opacityOf * weights[i]).roundToInt().coerceIn(0, 255)
                    canvas.drawPath(path, paint)
                }
            }
            bitmap.prepareToDraw()
            return SoftShadows(bitmap, l, t)
        }
    }
}
