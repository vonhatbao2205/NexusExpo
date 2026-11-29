package com.nexus.expo.feature.map.render

import android.graphics.LinearGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.mapengine.SceneRect
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Lighting follows the projected architecture: lit roofs and walls that darken toward their foot. The camera only scales
 * the already shaded faces. Contact shadows live in [SoftShadows].
 */
internal class MapLighting(scene: ProjectedScene, private val render: MapRenderModel, private val palette: MapPalette) {
    // The Ring is split for depth sorting. Its roof shares one gradient across all sectors.
    private val ringRoof = scene.items.asSequence().filter { it.objectIndex < 0 }.map { it.bounds }
        .reduceOrNull(SceneRect::union)?.let { roofLight(it, palette.ring) } ?: unused

    private val items = scene.items

    /**
     * Brushes of each face, built the first time an object is drawn: while the selected stand rises only its own
     * faces are recorded again (see [BaseLayer]), so only its brushes are built for each frame of the lift.
     */
    private val faces = arrayOfNulls<Array<Brush>>(scene.items.size)

    fun face(i: Int, f: Int): Brush = (faces[i] ?: build(i).also { faces[i] = it })[f]

    private fun build(i: Int): Array<Brush> {
        val item = items[i]
        val k = item.objectIndex
        val side = if (k < 0) palette.ringSide else render.side[k]
        return Array(item.faces.size) { f ->
            val face = item.faces[f]
            when (face.role) {
                FaceRole.TOP -> if (k < 0) ringRoof else roofLight(ProjectedScene.boundsOf(face.points), render.top[k])
                FaceRole.SIDE -> wallLight(face.points, side.shade(face.shade))
                else -> unused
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
    }
}
