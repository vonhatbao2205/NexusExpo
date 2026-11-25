package com.nexus.expo.feature.map.render

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.CameraBounds
import com.nexus.expo.mapengine.SceneRect
import com.nexus.expo.mapengine.Viewport
import com.nexus.expo.mapengine.ZoomLimits
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Owns the [Camera] of the map and every way it can change: pan, pinch-zoom around the fingers,
 * fling inertia, fly-to and reset. Every change is clamped by [CameraBounds] so the venue can never be
 * dragged off-screen or zoomed beyond its limits.
 */
@Stable
class MapCameraController(private val density: Float) {
    var camera by mutableStateOf(Camera(1f, 0f, 0f))
        private set
    var viewport by mutableStateOf(Viewport(0f, 0f))
        private set
    private var content: SceneRect = SceneRect(0f, 0f, 1f, 1f)
    var limits: ZoomLimits = ZoomLimits(0.1f, 10f)
        private set
    var initialized by mutableStateOf(false)
        private set
    private var animationJob: Job? = null
    /** True once the user (or a fly-to) moved the camera; until then layout changes re-fit the view. */
    private var touched = false
    private val progress = Animatable(0f)

    val dpPerMetre: Float get() = camera.scale / density

    fun configure(contentRect: SceneRect, newViewport: Viewport, restore: ((SceneRect, Viewport) -> Camera?)? = null) {
        val first = !initialized
        val viewportChanged = newViewport != viewport
        content = contentRect.inflate(10f)
        viewport = newViewport
        if (newViewport.isEmpty) return
        limits = CameraBounds.zoomLimits(content, newViewport, density)
        camera = when {
            first -> restore?.invoke(content, newViewport)?.also { touched = true } ?: home()
            viewportChanged && !touched -> home()
            else -> camera
        }.let { CameraBounds.clamp(it, content, newViewport, limits) }
        initialized = true
    }

    /** The default view: the whole level fitted in the visible area. */
    fun home(): Camera = Camera.fit(content, viewport.copy(insetRight = 0f, insetLeft = 0f), paddingPx = 6f * density)

    fun stopAnimation() {
        animationJob?.cancel()
        animationJob = null
    }

    fun panBy(dx: Float, dy: Float) {
        touched = true
        camera = CameraBounds.clamp(camera.panBy(dx, dy), content, viewport, limits)
    }

    fun zoomBy(factor: Float, focusX: Float, focusY: Float) {
        camera = CameraBounds.clamp(camera.zoomAround(focusX, focusY, factor, limits), content, viewport, limits)
    }

    fun transform(panX: Float, panY: Float, zoom: Float, focusX: Float, focusY: Float) {
        touched = true
        val zoomed = camera.zoomAround(focusX, focusY, zoom, limits).panBy(panX, panY)
        camera = CameraBounds.clamp(zoomed, content, viewport, limits)
    }

    /** Inertia after a pan gesture (exponential decay of the release velocity). */
    suspend fun fling(vx: Float, vy: Float) = coroutineScope {
        val speed = hypot(vx, vy)
        if (speed < 300f) return@coroutineScope
        animationJob?.cancel()
        animationJob = launch {
            var last = 0f
            val ux = vx / speed
            val uy = vy / speed
            AnimationState(initialValue = 0f, initialVelocity = speed).animateDecay(exponentialDecay(frictionMultiplier = 1.6f)) {
                val delta = value - last
                last = value
                val before = camera
                panBy(ux * delta, uy * delta)
                if (before == camera) cancelAnimation()
            }
        }
    }

    suspend fun animateTo(target: Camera, durationMs: Int = 650) = coroutineScope {
        animationJob?.cancel()
        touched = true
        val clamped = CameraBounds.clamp(target, content, viewport, limits)
        val from = camera
        animationJob = launch {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMs, easing = EaseInOutExpo)) {
                camera = from.lerp(clamped, value)
            }
        }
    }

    suspend fun reset() = animateTo(home())

    /** Centres the scene point in the visible area, zooming in to at least [minDpPerMetre]. */
    suspend fun flyTo(sceneX: Float, sceneY: Float, minDpPerMetre: Float = 6.5f) {
        val scale = maxOf(camera.scale, minDpPerMetre * density).coerceIn(limits.min, limits.max)
        animateTo(Camera.centeredOn(sceneX, sceneY, scale, viewport))
    }

    fun snapTo(target: Camera) {
        camera = CameraBounds.clamp(target, content, viewport, limits)
    }

    companion object {
        val EaseInOutExpo = CubicBezierEasing(0.83f, 0f, 0.17f, 1f)
    }
}
