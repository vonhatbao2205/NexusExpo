package com.nexus.expo.feature.map.render

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.mapengine.SceneRect
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Lighting follows the projected architecture. The camera only scales the already shaded faces. */
internal class MapLighting(scene: ProjectedScene, paths: ScenePaths, render: MapRenderModel, palette: MapPalette) {
    // The Ring is split for depth sorting. Its roof shares one gradient across all sectors.
    private val ringRoof = scene.items.asSequence().filter { it.objectIndex < 0 }.map { it.bounds }
        .reduceOrNull(SceneRect::union)?.let { roofLight(it, palette.ring) } ?: unused

    val faces: Array<Array<Brush>> = Array(scene.items.size) { i ->
        val item = scene.items[i]
        val k = item.objectIndex
        val side = if (k < 0) palette.ringSide else render.side[k]
        Array(item.faces.size) { f ->
            val face = item.faces[f]
            when (face.role) {
                FaceRole.TOP -> if (k < 0) ringRoof else roofLight(ProjectedScene.boundsOf(face.points), render.top[k])
                FaceRole.SIDE -> wallLight(face.points, side.shade(face.shade))
                else -> unused
            }
        }
    }

    private class ShadowGroup(val opacity: Float, val path: Path)
    private val shadowGroups = buildMap<Float, Path> {
        for (i in scene.items.indices) {
            val item = scene.items[i]
            val shadow = item.faces.indexOfFirst { it.role == FaceRole.SHADOW }
            if (shadow < 0) continue
            val alpha = if (item.objectIndex >= 0) render.alpha[item.objectIndex] else 0.8f
            getOrPut(alpha) { Path() }.addPath(paths.faces[i][shadow].asAndroidPath())
        }
    }.map { (alpha, path) -> ShadowGroup(alpha, path) }.toTypedArray()

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL_AND_STROKE
        strokeJoin = Paint.Join.ROUND
    }

    /** Overlapping low-opacity silhouettes build a penumbra in metres. Batching by opacity keeps
     * filtered objects faint and avoids an extra draw call per building for every shadow band. */
    fun drawShadows(scope: DrawScope, color: Color, strength: Float) {
        val canvas = scope.drawContext.canvas.nativeCanvas
        shadowPaint.color = color.toArgb()
        for (group in shadowGroups) {
            for (i in shadowWidths.indices) {
                shadowPaint.strokeWidth = shadowWidths[i]
                shadowPaint.alpha = (255 * strength * group.opacity * shadowWeights[i]).roundToInt()
                canvas.drawPath(group.path, shadowPaint)
            }
        }
    }

    private fun roofLight(b: SceneRect, color: Color): Brush =
        ramp(b.left, b.top, b.right, b.bottom, color.shade(1.12f), color.shade(0.92f))

    /** On a quad the first edge is the sill. Its normal keeps the dark band parallel to the foot
     * of the wall even on a steep angle. Other profiles get a vertical falloff. */
    private fun wallLight(p: FloatArray, color: Color): Brush {
        if (p.size != 8) {
            val bounds = ProjectedScene.boundsOf(p)
            return ramp(bounds.left, bounds.bottom, bounds.left, bounds.top, color.shade(0.72f), color.shade(1.04f), color)
        }
        val dx = p[2] - p[0]
        val dy = p[3] - p[1]
        val length = hypot(dx, dy)
        if (length < 0.001f) return SolidColor(color)
        val nx = -dy / length
        val ny = dx / length
        // A pitched roof can meet the sill at either end. Use the deeper end of the wall.
        val atStart = (p[6] - p[0]) * nx + (p[7] - p[1]) * ny
        val atEnd = (p[4] - p[2]) * nx + (p[5] - p[3]) * ny
        val distance = if (abs(atStart) >= abs(atEnd)) atStart else atEnd
        return ramp(p[0], p[1], p[0] + nx * distance, p[1] + ny * distance,
            color.shade(0.72f), color.shade(1.04f), color)
    }

    private fun ramp(x0: Float, y0: Float, x1: Float, y1: Float, start: Color, end: Color, middle: Color? = null): Brush {
        if (hypot(x1 - x0, y1 - y0) < 0.001f) return SolidColor(end)
        val shader = if (middle == null) {
            LinearGradient(x0, y0, x1, y1, start.toArgb(), end.toArgb(), Shader.TileMode.CLAMP)
        } else {
            LinearGradient(x0, y0, x1, y1, intArrayOf(start.toArgb(), middle.toArgb(), end.toArgb()),
                wallStops, Shader.TileMode.CLAMP)
        }
        return ShaderBrush(shader)
    }

    private companion object {
        val unused = SolidColor(Color.Transparent)
        val wallStops = floatArrayOf(0f, 0.36f, 1f)
        val shadowWidths = floatArrayOf(2.8f, 2.1f, 1.5f, 0.9f, 0.4f, 0.08f)
        val shadowWeights = floatArrayOf(0.045f, 0.09f, 0.15f, 0.2f, 0.24f, 0.28f)
    }
}
