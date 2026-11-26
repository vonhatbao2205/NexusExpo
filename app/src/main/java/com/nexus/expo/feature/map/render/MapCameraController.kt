package com.nexus.expo.feature.map.render

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.CameraBounds
import com.nexus.expo.mapengine.SceneRect
import com.nexus.expo.mapengine.Viewport
import com.nexus.expo.mapengine.ZoomLimits
import kotlin.math.hypot
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Owns the [Camera] of the map and every way it can change: pan, pinch-zoom around the fingers, fling
 * inertia, double-tap zoom, fly-to, reset and the glide to a new level. One controller lives as long as the
 * map screen (it is **not** recreated per level), so the gesture detectors always drive the camera that is
 * drawn. Programmatic moves run one at a time in [scope]; a new move or a finger touching the map cancels
 * the running one. User moves are clamped by [CameraBounds] so the venue can never leave the screen.
 */
@Stable
class MapCameraController(private val density: Float, private val scope: CoroutineScope) {
    var camera by mutableStateOf(Camera(1f, 0f, 0f))
        private set
    var viewport by mutableStateOf(Viewport(0f, 0f))
        private set
    var initialized by mutableStateOf(false)
        private set
    var limits: ZoomLimits = ZoomLimits(0.1f, 10f)
        private set

    /** Key of the content currently framed (the level id); changes only after [configure] switched to it. */
    var contentKey: Any? by mutableStateOf(null)
        private set

    /**
     * True while the camera moves (finger down and dragging, fling, fly-to, level glide), cleared a moment after it
     * settles. Frosted chrome switches to its solid surface meanwhile, so the map is not re-blurred every frame.
     */
    var moving by mutableStateOf(false)
        private set
    private var settleJob: Job? = null

    private var content: SceneRect = SceneRect(0f, 0f, 1f, 1f)
    private var job: Job? = null
    /** True once the user (or a fly-to) moved the camera; until then layout changes re-fit the view. */
    private var touched = false

    val dpPerMetre: Float get() = camera.scale / density

    /**
     * Called after every layout with the projected bounds of the level being shown. [key] identifies the level:
     * when it changes the camera glides to the new level's overview instead of jumping. [restore] provides the
     * saved camera the first time the screen is laid out (rotation, process death, return from the 3D view).
     */
    fun configure(key: Any, contentRect: SceneRect, newViewport: Viewport, restore: () -> Camera?) {
        if (newViewport.isEmpty) return
        val first = !initialized
        val keyChanged = !first && key != contentKey
        val viewportChanged = newViewport != viewport
        val inflated = contentRect.inflate(10f)
        if (!first && !keyChanged && !viewportChanged && inflated == content) return
        content = inflated
        viewport = newViewport
        contentKey = key
        limits = CameraBounds.zoomLimits(content, newViewport, density)
        when {
            first -> {
                camera = clamp(restore()?.also { touched = true } ?: home())
                initialized = true
            }
            keyChanged -> {
                animateTo(home(), LEVEL_MS)
                touched = false
            }
            job != null -> Unit                           // a running move clamps its own target
            viewportChanged && !touched -> camera = clamp(home())
            else -> camera = clamp(camera)
        }
    }

    /** The default view: the whole level fitted in the visible area. */
    fun home(): Camera = Camera.fit(content, viewport.copy(insetRight = 0f, insetLeft = 0f), paddingPx = 6f * density)

    /** Stops any programmatic move (a finger touched the map). */
    fun stop() {
        job?.cancel()
        job = null
    }

    /** A drag or pinch started or ended (the end may hand over to a fling). */
    fun gesture(active: Boolean) {
        if (active) markMoving() else if (job == null) settleSoon()
    }

    /** One step of a pan / pinch gesture: zoom by [zoom] around the fingers' centroid, then pan. */
    fun transform(panX: Float, panY: Float, zoom: Float, focusX: Float, focusY: Float) {
        touched = true
        camera = clamp(camera.zoomAround(focusX, focusY, zoom, limits).panBy(panX, panY))
    }

    /** Inertia after a one-finger pan: exponential decay of the release velocity (px/s). */
    fun fling(vx: Float, vy: Float) {
        val speed = hypot(vx, vy)
        if (speed < MIN_FLING_PX_S * density) return
        val ux = vx / speed
        val uy = vy / speed
        launch {
            var last = 0f
            AnimationState(initialValue = 0f, initialVelocity = speed).animateDecay(exponentialDecay(frictionMultiplier = 1.4f)) {
                val delta = value - last
                last = value
                val before = camera
                camera = clamp(camera.panBy(ux * delta, uy * delta))
                if (before == camera) cancelAnimation()      // hit the pan limit: stop instead of idling
            }
        }
    }

    /**
     * Animated move to [target]. The centre of the visible area travels in a straight line, the scale changes
     * geometrically, and flights longer than a screen width zoom out slightly mid-way.
     */
    fun animateTo(target: Camera, durationMs: Int = FLY_MS, onArrive: (() -> Unit)? = null) {
        val to = clamp(target)
        val from = camera
        val ax = viewport.visibleCenterX
        val ay = viewport.visibleCenterY
        val travelPx = hypot(from.toSceneX(ax) - to.toSceneX(ax), from.toSceneY(ay) - to.toSceneY(ay)) * from.scale
        val diagonal = hypot(viewport.visibleWidth, viewport.visibleHeight)
        val hop = ((travelPx / diagonal - 0.6f) * 0.22f).coerceIn(0f, 0.32f)
        val duration = (durationMs + (hop * 900f)).toInt()
        launch {
            animate(0f, 1f, animationSpec = tween(duration, easing = NexusMotion.Emphasized)) { t, _ ->
                camera = from.interpolate(to, t, ax, ay, hop)
            }
            onArrive?.invoke()
        }
    }

    /** Double tap: zoom in around the finger, or back out to the overview when already zoomed in. */
    fun doubleTapZoom(focusX: Float, focusY: Float) {
        if (camera.scale >= limits.max * 0.8f) {
            animateTo(home())
            return
        }
        val from = camera
        val target = clamp(from.zoomAround(focusX, focusY, DOUBLE_TAP_ZOOM, limits))
        val ratio = target.scale / from.scale
        // focus-preserving zoom; whatever the clamp corrected is blended in over the same curve
        val unclamped = from.zoomAround(focusX, focusY, ratio, limits)
        val fixX = target.offsetX - unclamped.offsetX
        val fixY = target.offsetY - unclamped.offsetY
        launch {
            animate(0f, 1f, animationSpec = tween(ZOOM_MS, easing = NexusMotion.Emphasized)) { t, _ ->
                val step = from.zoomAround(focusX, focusY, ratio.pow(t), limits)
                camera = Camera(step.scale, step.offsetX + fixX * t, step.offsetY + fixY * t)
            }
        }
    }

    /** Back to the overview of the current level. */
    fun reset() = animateTo(home())

    /**
     * Centres the scene point in the visible area, zooming in to at least [minDpPerMetre]. [onArrive] runs when the
     * flight completes (not when a finger or another move interrupts it).
     */
    fun flyTo(sceneX: Float, sceneY: Float, minDpPerMetre: Float = 6.5f, onArrive: (() -> Unit)? = null) {
        val scale = maxOf(camera.scale, minDpPerMetre * density).coerceIn(limits.min, limits.max)
        animateTo(Camera.centeredOn(sceneX, sceneY, scale, viewport), onArrive = onArrive)
    }

    /** Immediate move without animation (used to keep the view steady while the projection changes). */
    fun snapTo(target: Camera) {
        camera = clamp(target)
    }

    private fun clamp(c: Camera): Camera = CameraBounds.clamp(c, content, viewport, limits)

    private fun launch(block: suspend () -> Unit) {
        job?.cancel()
        touched = true
        markMoving()
        val next = scope.launch { block() }
        job = next
        next.invokeOnCompletion { if (job === next) { job = null; settleSoon() } }
    }

    private fun markMoving() {
        settleJob?.cancel()
        settleJob = null
        if (!moving) moving = true
    }

    private fun settleSoon() {
        settleJob?.cancel()
        settleJob = scope.launch {
            kotlinx.coroutines.delay(SETTLE_MS)
            moving = false
        }
    }

    private companion object {
        const val FLY_MS = 620
        const val LEVEL_MS = 560
        const val ZOOM_MS = 340
        const val DOUBLE_TAP_ZOOM = 2.2f
        const val MIN_FLING_PX_S = 120f
        const val SETTLE_MS = 450L
    }
}
