package com.nexus.expo.mapengine

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Camera = the affine transform from scene space to screen pixels:
 * ```
 * screen.x = scene.x · scale + offsetX
 * screen.y = scene.y · scale + offsetY
 * scene.x  = (screen.x - offsetX) / scale
 * scene.y  = (screen.y - offsetY) / scale
 * ```
 * Immutable so that it can be stored in Compose state and animated as a whole.
 */
data class Camera(val scale: Float, val offsetX: Float, val offsetY: Float) {

    fun toScreenX(sceneX: Float): Float = sceneX * scale + offsetX
    fun toScreenY(sceneY: Float): Float = sceneY * scale + offsetY
    fun toSceneX(screenX: Float): Float = (screenX - offsetX) / scale
    fun toSceneY(screenY: Float): Float = (screenY - offsetY) / scale

    fun panBy(dx: Float, dy: Float): Camera = copy(offsetX = offsetX + dx, offsetY = offsetY + dy)

    /**
     * Zooms by [factor] keeping the scene point under ([focusX], [focusY]) fixed on screen —
     * this is what makes pinch-to-zoom happen "around the centre of the two fingers".
     */
    fun zoomAround(focusX: Float, focusY: Float, factor: Float, limits: ZoomLimits): Camera {
        val newScale = (scale * factor).coerceIn(limits.min, limits.max)
        val applied = newScale / scale
        return Camera(
            scale = newScale,
            offsetX = focusX - (focusX - offsetX) * applied,
            offsetY = focusY - (focusY - offsetY) * applied,
        )
    }

    /**
     * Camera at progress [t] (0‥1) of a flight to [to], seen through the screen point ([anchorX], [anchorY])
     * (normally the centre of the visible area):
     * * the scene point under the anchor moves along the straight line between both views,
     * * the scale is interpolated geometrically (constant perceived zoom speed),
     * * [hop] > 0 pulls the scale back by up to that fraction mid-flight (`1 − hop·sin πt`), so long
     *   flights zoom out a little, travel, and zoom back in instead of sliding across the plan.
     */
    fun interpolate(to: Camera, t: Float, anchorX: Float, anchorY: Float, hop: Float = 0f): Camera {
        val fromX = toSceneX(anchorX); val fromY = toSceneY(anchorY)
        val toX = to.toSceneX(anchorX); val toY = to.toSceneY(anchorY)
        val cx = fromX + (toX - fromX) * t
        val cy = fromY + (toY - fromY) * t
        val dip = 1f - hop * sin(PI.toFloat() * t)
        val s = (scale * (to.scale / scale).toDouble().pow(t.toDouble())).toFloat() * dip
        return Camera(s, anchorX - cx * s, anchorY - cy * s)
    }

    companion object {
        /** Camera that fits [content] inside the visible part of [viewport]. */
        fun fit(content: SceneRect, viewport: Viewport, paddingPx: Float = 24f): Camera {
            val w = max(1f, viewport.visibleWidth - paddingPx * 2)
            val h = max(1f, viewport.visibleHeight - paddingPx * 2)
            val scale = min(w / content.width, h / content.height)
            return centeredOn(content.centerX, content.centerY, scale, viewport)
        }

        /** Camera with [scale] that puts the scene point (x, y) at the centre of the visible area. */
        fun centeredOn(x: Float, y: Float, scale: Float, viewport: Viewport): Camera =
            Camera(scale, viewport.visibleCenterX - x * scale, viewport.visibleCenterY - y * scale)
    }
}

data class ZoomLimits(val min: Float, val max: Float)

/** Screen area of the canvas plus the insets covered by floating UI (search bar, bottom sheet…). */
data class Viewport(
    val width: Float,
    val height: Float,
    val insetLeft: Float = 0f,
    val insetTop: Float = 0f,
    val insetRight: Float = 0f,
    val insetBottom: Float = 0f,
) {
    val visibleWidth: Float get() = max(1f, width - insetLeft - insetRight)
    val visibleHeight: Float get() = max(1f, height - insetTop - insetBottom)
    val visibleCenterX: Float get() = insetLeft + visibleWidth / 2f
    val visibleCenterY: Float get() = insetTop + visibleHeight / 2f
    val isEmpty: Boolean get() = width <= 1f || height <= 1f
}

data class SceneRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = max(1f, right - left)
    val height: Float get() = max(1f, bottom - top)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
    fun inflate(by: Float) = SceneRect(left - by, top - by, right + by, bottom + by)
    fun union(o: SceneRect) = SceneRect(min(left, o.left), min(top, o.top), max(right, o.right), max(bottom, o.bottom))
}

/**
 * Pan/zoom limits.
 *
 * * Zoom: from 70 % of the "fit whole level" scale up to a fixed physical maximum (pixels per metre).
 * * Pan: the content can be dragged until one of its edges reaches the centre of the visible area.
 *   Invariant: the centre of the visible area is always over the map, so the map can never be
 *   thrown off-screen (worst case, zoomed in at a corner, a quarter of the visible area shows it).
 */
object CameraBounds {
    const val MAX_PX_PER_METRE_DP = 34f

    fun zoomLimits(content: SceneRect, viewport: Viewport, density: Float): ZoomLimits {
        val fitScale = Camera.fit(content, viewport).scale
        return ZoomLimits(min = fitScale * 0.7f, max = max(fitScale * 2f, MAX_PX_PER_METRE_DP * density))
    }

    fun clamp(camera: Camera, content: SceneRect, viewport: Viewport, limits: ZoomLimits): Camera {
        val scale = camera.scale.coerceIn(limits.min, limits.max)
        val cx = viewport.visibleCenterX
        val cy = viewport.visibleCenterY
        val minX = cx - content.right * scale
        val maxX = cx - content.left * scale
        val minY = cy - content.bottom * scale
        val maxY = cy - content.top * scale
        return Camera(scale, camera.offsetX.coerceIn(minX, maxX), camera.offsetY.coerceIn(minY, maxY))
    }
}
