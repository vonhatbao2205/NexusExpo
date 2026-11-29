package com.nexus.expo.feature.map.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import com.nexus.expo.mapengine.Camera
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The base layer (floors, buildings, logos, route) recorded in scene space and replayed under the camera.
 *
 * With district floors, lit walls, domes, seating and branded roofs the base is well over a thousand draw calls;
 * recording them on every frame of a pan took about 20 ms of the UI thread. The scene does not move with the camera,
 * so it is recorded into [GraphicsLayer]s (display lists, not bitmaps: zooming in stays sharp) and only replayed while
 * the visitor pans and zooms. A recording is redone when what it shows changes (level, tilt, colours, night,
 * finishes, shadows, a logo arriving) or when the zoom moves to another step of [STEP]: stroke widths and the size
 * from which roof decals show are meant to stay constant on screen, so they are drawn for the step's scale.
 *
 * The selected object is recorded on its own, between the objects behind it ([back], which also holds the floor) and
 * those in front ([front]). While it rises after a tap the scene is rebuilt on every frame, but only the selected
 * object changes, so only its small recording is redone and the painter's order stays right.
 */
internal class BaseLayer(
    private val back: GraphicsLayer,
    private val hot: GraphicsLayer,
    private val front: GraphicsLayer,
    density: Float,
) {
    private val strokes = MapStrokes(density)
    private var sceneKey: List<Any?>? = null
    private var hotFrame: LevelFrame? = null
    private var hotIndex = -1
    private var originX = 0f
    private var originY = 0f
    private var layerSize = IntSize(1, 1)

    fun DrawScope.draw(
        frame: LevelFrame,
        cam: Camera,
        p: MapPalette,
        night: Float,
        materials: ArchitectureMaterials,
        floors: ZoneFloors,
    ) {
        drawRect(p.backdrop)
        val refScale = STEP.pow((ln(cam.scale) / ln(STEP)).roundToInt().toFloat())
        val scene = frame.scene
        val sel = frame.render.selectedIndex
        val hotItem = if (sel >= 0) scene.objectItems[sel] else null
        val h = if (hotItem != null) scene.items.indexOf(hotItem) else -1
        // Everything a new frame can change apart from the selected object's own geometry (its lift).
        val key = listOf(
            frame.model, scene.projection.tiltDeg, scene.projection.rotationDeg, frame.render, frame.paths.route.size,
            p, night, floors, refScale, frame.logos.size, frame.landmarks.size, frame.shadows, h,
        )
        if (key != sceneKey) {
            sceneKey = key
            val b = scene.bounds
            originX = b.left - MARGIN
            originY = b.top - MARGIN
            layerSize = IntSize(ceil(b.right - b.left + 2 * MARGIN).toInt().coerceAtLeast(1),
                ceil(b.bottom - b.top + 2 * MARGIN).toInt().coerceAtLeast(1))
            val last = scene.items.size - 1
            back.record(layerSize) {
                translate(-originX, -originY) {
                    drawBaseScene(frame, refScale, p, night, strokes, materials, floors, ground = true,
                        items = if (h >= 0) 0 until h else 0..last)
                }
            }
            front.record(layerSize) {
                if (h >= 0) translate(-originX, -originY) {
                    drawBaseScene(frame, refScale, p, night, strokes, materials, floors, ground = false, items = h + 1..last)
                }
            }
            hotFrame = null
        }
        if (h >= 0 && (frame !== hotFrame || h != hotIndex)) {
            hotFrame = frame
            hotIndex = h
            hot.record(layerSize) {
                translate(-originX, -originY) {
                    drawBaseScene(frame, refScale, p, night, strokes, materials, floors, ground = false, items = h..h)
                }
            }
        }
        withTransform({
            translate(cam.offsetX, cam.offsetY)
            scale(cam.scale, cam.scale, Offset.Zero)
            translate(originX, originY)
        }) {
            drawLayer(back)
            if (h >= 0) {
                drawLayer(hot)
                drawLayer(front)
            }
        }
    }

    private companion object {
        /** Zoom ratio between two recordings: strokes drift at most about ±10 % from their screen width. */
        const val STEP = 1.22f
        /** Scene units around the scene bounds that the recordings keep (halos, the ghost floor, a lifted stand). */
        const val MARGIN = 40f
    }
}
