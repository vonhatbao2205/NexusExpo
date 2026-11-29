package com.nexus.expo.feature.map.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import com.nexus.expo.mapengine.Camera
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The base layer (floors, buildings, logos, route): recorded once in scene space, and while the view holds still,
 * rendered into textures that a pan only moves.
 *
 * *Recordings.* With district floors, lit walls, domes, seating and branded roofs the base is well over a thousand
 * draw calls; recording them on every frame of a pan took about 20 ms of the UI thread. The scene does not move with
 * the camera, so it is recorded into [GraphicsLayer]s in scene space (display lists, not bitmaps) and replayed under
 * the camera transform. A recording is redone when what it shows changes (level, tilt, colours, night, finishes,
 * shadows, a logo arriving) or when the zoom moves to another step of [STEP]: stroke widths and the size from which
 * roof decals show are meant to stay constant on screen, so they are drawn for the step's scale. The selected object
 * is recorded on its own ([hot]) between the objects behind it ([back], which also holds the floor) and those in front
 * ([front]), so its lift after a tap only re-records that one object and the painter's order stays right.
 *
 * *Textures.* Replaying the recordings still has the GPU draw every face, gradient, finish and logo on every frame,
 * which a phone GPU cannot keep up with at 120 Hz. So once the zoom holds still, the recordings are rendered into an
 * offscreen texture at screen resolution covering the view plus a margin, and a pan only moves that texture. With a
 * selection there are two textures, behind and in front of the selected object, which is drawn live between them:
 * its lift animates without rendering the rest of the venue again. A texture is rendered again when the zoom or its
 * content changes, or when a pan reaches the edge of its margin; while the zoom or the venue keeps changing (a pinch,
 * a tilt) the recordings are drawn directly instead, so no texture is rendered only to be thrown away.
 */
internal class BaseLayer(
    private val back: GraphicsLayer,
    private val hot: GraphicsLayer,
    private val front: GraphicsLayer,
    whole: GraphicsLayer,
    behind: GraphicsLayer,
    ahead: GraphicsLayer,
    density: Float,
) {
    private val strokes = MapStrokes(density)
    private var sceneKey: List<Any?>? = null
    private var hotFrame: LevelFrame? = null
    private var hotIndex = -1
    private var originX = 0f
    private var originY = 0f
    private var layerSize = IntSize(1, 1)
    private var lastScale = 0f
    /** Scene index of the selected object in the last [draw], -1 without a selection. */
    private var hotIndexDrawn = -1

    /** The whole base, used without a selection. */
    private val wholeTexture = PanTexture(whole)

    /** Everything behind / in front of the selected object, used with a selection. */
    private val behindTexture = PanTexture(behind)
    private val aheadTexture = PanTexture(ahead)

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
        val sceneChanged = key != sceneKey
        if (sceneChanged) {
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
        hotIndexDrawn = h
        val zooming = cam.scale != lastScale
        lastScale = cam.scale
        if (sceneChanged || zooming) {
            // still changing: draw the recordings directly and render textures once things settle
            wholeTexture.invalidate()
            behindTexture.invalidate()
            aheadTexture.invalidate()
            drawRecording(cam, back)
            if (h >= 0) {
                drawRecording(cam, hot)
                drawRecording(cam, front)
            }
            return
        }
        val margin = (TEXTURE_MARGIN * min(size.width, size.height)).roundToInt()
        if (h < 0) {
            with(behindTexture) { release() }
            with(aheadTexture) { release() }
            with(wholeTexture) { draw(cam, margin) { drawRecording(cam, back, it) } }
        } else {
            with(wholeTexture) { release() }
            with(behindTexture) { draw(cam, margin) { drawRecording(cam, back, it) } }
            drawRecording(cam, hot)
            with(aheadTexture) { draw(cam, margin) { drawRecording(cam, front, it) } }
        }
    }

    /** True when the textures of the last [draw] are still valid, so [drawFrozen] can show the base without replaying. */
    val canFreeze: Boolean
        get() = sceneKey != null && if (hotIndexDrawn < 0) wholeTexture.ready else behindTexture.ready && aheadTexture.ready

    /**
     * Draws the base as it was last drawn, from its textures moved and scaled to [cam]. Used for the outgoing level
     * of a level switch: it only fades and slides away while the camera glides, so a slightly resampled texture is
     * fine and saves replaying the whole venue on every frame. Call only when [canFreeze].
     */
    fun DrawScope.drawFrozen(cam: Camera, p: MapPalette) {
        drawRect(p.backdrop)
        if (hotIndexDrawn < 0) {
            with(wholeTexture) { drawScaled(cam) }
        } else {
            with(behindTexture) { drawScaled(cam) }
            drawRecording(cam, hot)
            with(aheadTexture) { drawScaled(cam) }
        }
    }

    /** Replays [layer] under the camera; [shift] moves it into a texture that starts [shift] px before the view. */
    private fun DrawScope.drawRecording(cam: Camera, layer: GraphicsLayer, shift: Float = 0f) {
        withTransform({
            translate(cam.offsetX + shift, cam.offsetY + shift)
            scale(cam.scale, cam.scale, Offset.Zero)
            translate(originX, originY)
        }) { drawLayer(layer) }
    }

    /** An offscreen texture of part of the base, at the zoom and position it was rendered for. */
    private class PanTexture(private val layer: GraphicsLayer) {
        init { layer.compositingStrategy = CompositingStrategy.Offscreen }

        private var valid = false
        private var scale = 0f
        private var offsetX = 0f
        private var offsetY = 0f
        private var margin = 0
        private var extent = IntSize.Zero

        fun invalidate() { valid = false }

        /** Rendered and not invalidated since. */
        val ready: Boolean get() = valid && extent != TINY

        /**
         * Draws the texture under [cam] although it was rendered for another camera: a point at texture pixel u was
         * at screen u − margin, scene (u − margin − offset) / scale, and lands at that scene point times the new scale
         * plus the new offset.
         */
        fun DrawScope.drawScaled(cam: Camera) {
            val k = cam.scale / scale
            withTransform({
                translate(cam.offsetX - k * (offsetX + margin), cam.offsetY - k * (offsetY + margin))
                scale(k, k, Offset.Zero)
            }) { drawLayer(layer) }
        }

        /** Frees the texture while it is not used (a 1 × 1 recording). */
        fun DrawScope.release() {
            if (extent == TINY) return
            layer.record(TINY) {}
            extent = TINY
            valid = false
        }

        fun DrawScope.draw(cam: Camera, wantedMargin: Int, content: DrawScope.(shift: Float) -> Unit) {
            val wanted = IntSize(size.width.roundToInt() + 2 * wantedMargin, size.height.roundToInt() + 2 * wantedMargin)
            if (!valid || cam.scale != scale || wanted != extent ||
                abs(cam.offsetX - offsetX) > margin || abs(cam.offsetY - offsetY) > margin
            ) {
                valid = true
                scale = cam.scale
                offsetX = cam.offsetX
                offsetY = cam.offsetY
                margin = wantedMargin
                extent = wanted
                layer.record(wanted) { content(wantedMargin.toFloat()) }
            }
            // whole pixels, so the texture is copied rather than resampled while it slides
            translate((cam.offsetX - offsetX - margin).roundToInt().toFloat(), (cam.offsetY - offsetY - margin).roundToInt().toFloat()) {
                drawLayer(layer)
            }
        }

        private companion object {
            val TINY = IntSize(1, 1)
        }
    }

    private companion object {
        /** Zoom ratio between two recordings: strokes drift at most about ±10 % from their screen width. */
        const val STEP = 1.22f
        /** Scene units around the scene bounds that the recordings keep (halos, the ghost floor, a lifted stand). */
        const val MARGIN = 40f
        /** Margin of a pan texture on each side, as a share of the view's shorter side. */
        const val TEXTURE_MARGIN = 0.3f
    }
}
