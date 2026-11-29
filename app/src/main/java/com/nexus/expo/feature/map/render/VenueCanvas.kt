package com.nexus.expo.feature.map.render

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Escalator
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import com.nexus.expo.designsystem.theme.ShadersSupported
import com.nexus.expo.designsystem.theme.rememberShaderClock
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.HitTester
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.model.venue.ServiceType
import kotlin.math.abs
import kotlin.math.max

/** Everything needed to draw one level, built by the screen whenever the level, view or state changes. */
@Immutable
class LevelFrame internal constructor(
    val scene: ProjectedScene,
    val paths: ScenePaths,
    val render: MapRenderModel,
    val labels: MapLabels,
    val logos: Map<Int, ImageBitmap>,
    /** Route direction marks in scene space: (x, y, angle in degrees) every few metres along the route. */
    val routeMarks: FloatArray,
    /** Roof decals and fascia bands of the exhibitor stands. */
    val dressing: BoothDressing,
    val landmarks: Map<String, ImageBitmap>,
    internal val markers: List<Landmark>,
    internal val lighting: MapLighting,
    /** Soft contact shadows, null while they are being rasterised or in the flat plan. */
    internal val shadows: SoftShadows?,
) {
    val model: SceneModel get() = scene.model
    val hitTester = HitTester(scene)

    internal fun markerAt(p: Offset): Int? = markers.firstOrNull { it.contains(p.x, p.y) }?.index
}

/** "Locating" ripple played where a fly-to lands: [progress] runs 0 → 1 once per [trigger]. */
class LocateRipple {
    val progress = Animatable(1f)
    var objectId: String? = null
        private set

    suspend fun play(id: String) {
        objectId = id
        progress.snapTo(0f)
        progress.animateTo(1f, tween(1500, easing = LinearEasing))
    }
}

/**
 * The venue map: one [Canvas]. It is the gesture surface and the accessibility node, and everything on the map is
 * drawn inside its draw block; no object, label or pin is a composable of its own.
 *
 * Within that block each kind of content keeps its own recording (a [GraphicsLayer], that is a display list), so a
 * change records again only what it affects and replays the rest:
 *
 * 1. *base*: scenery, route and the extruded objects in painter's order ([BaseLayer]: recorded in scene space and,
 *    while the zoom holds still, panned as a texture),
 * 2. *glow*: at night the route again, wide and blurred, so it reads as light (only when there is a route),
 * 3. *labels*: district names, codes, names, logos, service badges, route chevrons, plan pins and the selection pin,
 *    recorded again when the camera, the frame or the pin drop changes and replayed on any other frame,
 * 4. *fx*: the few animated marks (live pulse, locate ripple), drawn on every frame of their animation.
 *
 * A frame of the live pulse therefore draws a handful of circles and replays the other recordings, and a pan records
 * the labels again and slides the base texture.
 *
 * During a level switch the new level is drawn opaque and the [outgoing] level fades out on top of it, both sliding
 * with [levelShift]. Levels are keyed by id, so the outgoing level keeps its recordings, and it is drawn from what it
 * showed last (base textures and label recording, scaled to the gliding camera) instead of replaying the venue. When
 * [visible] is false (another tab covers the map) nothing is drawn and nothing animates.
 *
 * The content draws past the canvas on purpose (the panning texture keeps a margin around the viewport, the venue
 * extends beyond the screen), so the canvas clips to its own bounds: beside the navigation rail in landscape the map
 * must stop at the rail instead of painting over it.
 */
@Composable
fun VenueCanvas(
    frame: LevelFrame,
    outgoing: LevelFrame?,
    levelShift: State<Float>,
    levelDirection: Int,
    controller: MapCameraController,
    night: Float,
    visible: Boolean,
    locate: LocateRipple,
    contentDescription: String,
    onTap: (Int?) -> Unit,
    onLongPress: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val palette = remember(night) { MapPalette.blend(night) }
    val floorTiles = rememberFloorTiles(density, night)
    val icons = rememberMapIcons()
    val white = remember { ColorFilter.tint(Color.White) }
    val strokes = remember(density) { MapStrokes(density) }
    val shapes = remember(density) { MapShapes(density) }
    val rects = remember { LabelRects() }
    val current by rememberUpdatedState(frame)
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val slidePx = LEVEL_SLIDE_DP * density

    // the selection pin drops in with a spring each time the selection changes
    val pinDrop = remember { Animatable(1f) }
    val selectedId = frame.render.selectedIndex.takeIf { it >= 0 }?.let { frame.model.objects[it].id }
    LaunchedEffect(selectedId) {
        if (selectedId == null) return@LaunchedEffect
        pinDrop.snapTo(0f)
        pinDrop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f))
    }

    val inputs = LayerInputs(palette, night, density, icons, white, strokes, shapes, rects, floorTiles)
    val shifting = outgoing != null && outgoing.model.level.id != frame.model.level.id
    // the incoming level is always last; keyed by level, a level keeps its recordings when it becomes the outgoing one
    val drawings = (if (shifting) listOf(outgoing!!, frame) else listOf(frame))
        .map { f -> key(f.model.level.id) { rememberLevelDrawing(f, inputs) } }

    val glowOn = night > 0.05f && frame.paths.route.isNotEmpty()
    val glowClock = rememberShaderClock(running = visible && glowOn && ShadersSupported)
    val glowShader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GlowShader() else null }
    val glowSolid = remember(palette.primary) { SolidColor(palette.primary) }

    val locating by remember(locate) { derivedStateOf { locate.progress.value < 1f } }
    val pulse = if (visible && (frame.render.anyLive || locating)) {
        rememberInfiniteTransition(label = "fx")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "pulse")
    } else null
    // a few circles: alpha applied per mark, no offscreen buffer
    val fxLayer = rememberGraphicsLayer().apply { compositingStrategy = CompositingStrategy.ModulateAlpha }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .mapGestures(
                controller,
                onTap = { p ->
                    val f = current
                    val r = f.render
                    tap(f.markerAt(p) ?: f.hitTester.hitTest(p.x, p.y, controller.camera, TOUCH_SLOP_DP * density) { i ->
                        !r.filterActive || r.matches[i] || i == r.selectedIndex
                    })
                },
                onLongPress = { p ->
                    val f = current
                    val r = f.render
                    (f.markerAt(p) ?: f.hitTester.hitTest(p.x, p.y, controller.camera, TOUCH_SLOP_DP * density) { i -> !r.filterActive || r.matches[i] })
                        ?.let { longPress(it) }
                },
            ),
        contentDescription = contentDescription,
    ) {
        if (!visible) return@Canvas
        val cam = controller.camera
        val incoming = drawings.last()
        val glow = if (glowOn) glowShader?.brush(glowClock.value, palette.primary) ?: glowSolid else null
        if (!shifting) {
            with(incoming.painter) { drawLevel(incoming, cam, inputs, pinDrop.value, glow) }
        } else {
            // levelShift is read only while a switch runs, so a settled map never redraws for it. The new level is drawn
            // opaque and the old one fades out on top of it: the blend is the same as fading the new one in, without
            // rendering the new level offscreen.
            val t = levelShift.value
            drawRect(palette.backdrop)
            withTransform({ translate(0f, -slidePx * (1f - t) * levelDirection) }) {
                with(incoming.painter) { drawLevel(incoming, cam, inputs, pinDrop.value, glow) }
            }
            val out = drawings.first()
            with(out.painter) { drawOutgoing(out, cam, inputs, alpha = 1f - t, dy = slidePx * t * levelDirection) }
        }
        if (pulse != null) {
            val idx = locate.objectId?.let { frame.model.indexById[it] } ?: -1
            val fx: DrawScope.() -> Unit = { drawFx(frame, cam, palette, density, pulse.value, locate.progress.value, idx, strokes) }
            if (shifting) {
                fxLayer.record { fx() }
                fxLayer.alpha = levelShift.value
                drawLayer(fxLayer)
            } else fx()
        }
    }
}

/** What every level needs, grouped to keep the signatures readable. */
private class LayerInputs(
    val palette: MapPalette,
    val night: Float,
    val density: Float,
    val icons: MapIcons,
    val white: ColorFilter,
    val strokes: MapStrokes,
    val shapes: MapShapes,
    val rects: LabelRects,
    val floorTiles: FloorTiles,
)

/** One level as the canvas draws it: the frame, what is derived from it, and the recordings that persist. */
private class LevelDrawing(val frame: LevelFrame, val floors: ZoneFloors, val materials: ArchitectureMaterials, val painter: LevelPainter)

@Composable
private fun rememberLevelDrawing(frame: LevelFrame, l: LayerInputs): LevelDrawing {
    val floors = rememberZoneFloors(frame.scene, l.floorTiles)
    val materials = remember(frame.scene, frame.render, l.palette) { ArchitectureMaterials(frame.scene, frame.render, l.palette) }
    val back = rememberGraphicsLayer()
    val hot = rememberGraphicsLayer()
    val front = rememberGraphicsLayer()
    val whole = rememberGraphicsLayer()
    val behind = rememberGraphicsLayer()
    val ahead = rememberGraphicsLayer()
    val labels = rememberGraphicsLayer()
    val glow = rememberGraphicsLayer()
    val level = rememberGraphicsLayer()
    val painter = remember(back, hot, front, whole, behind, ahead, labels, glow, level, l.density) {
        LevelPainter(BaseLayer(back, hot, front, whole, behind, ahead, l.density), labels, glow, level, l.density)
    }
    return LevelDrawing(frame, floors, materials, painter)
}

/** Draws one level: base, night glow and labels; the outgoing level of a switch from what it last drew. */
private class LevelPainter(
    private val base: BaseLayer,
    private val labels: GraphicsLayer,
    private val glow: GraphicsLayer,
    private val level: GraphicsLayer,
    density: Float,
) {
    /** Android 12+ blurs the glow; older devices get the same wide strokes without blur, a bit fainter. */
    private val blurred = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    private var labelKey: LabelKey? = null

    init {
        if (blurred) glow.renderEffect = BlurEffect(9f * density, 9f * density, TileMode.Decal)
    }

    /**
     * The level fading out during a switch. While the camera glides to the new level, replaying this level's
     * recordings on every frame would draw the whole venue twice per frame, so it is drawn from what it showed last:
     * the base textures and the label recording, moved and scaled to the new camera, at [alpha] applied per draw (no
     * offscreen buffer). Without ready textures (a switch in the middle of a pinch) it is drawn in full, offscreen.
     */
    fun DrawScope.drawOutgoing(d: LevelDrawing, cam: Camera, l: LayerInputs, alpha: Float, dy: Float) {
        val labelCam = labelKey?.cam
        val frozen = base.canFreeze && labelCam != null
        level.compositingStrategy = if (frozen) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto
        level.record {
            if (frozen) {
                with(base) { drawFrozen(cam, l.palette) }
                val k = cam.scale / labelCam!!.scale
                withTransform({
                    translate(cam.offsetX - k * labelCam.offsetX, cam.offsetY - k * labelCam.offsetY)
                    scale(k, k, Offset.Zero)
                }) { drawLayer(labels) }
            } else {
                drawLevel(d, cam, l, pin = 1f, glowBrush = null)
            }
        }
        level.alpha = alpha
        level.translationY = dy
        drawLayer(level)
    }

    fun DrawScope.drawLevel(d: LevelDrawing, cam: Camera, l: LayerInputs, pin: Float, glowBrush: Brush?) {
        with(base) { draw(d.frame, cam, l.palette, l.night, d.materials, d.floors) }
        if (glowBrush != null) {
            glow.record { drawRouteGlow(d.frame, cam, l.strokes, glowBrush, l.night * if (blurred) 1f else 0.55f) }
            drawLayer(glow)
        }
        val key = LabelKey(d.frame, cam, l.palette, pin, size)
        if (key != labelKey) {
            labelKey = key
            labels.record { drawLabels(d.frame, cam, l.palette, l.density, l.icons, l.white, l.shapes, l.strokes, l.rects, pin) }
        }
        drawLayer(labels)
    }

    /** Everything the labels depend on; the frame compares by identity, so any new frame records them again. */
    private data class LabelKey(val frame: LevelFrame, val cam: Camera, val palette: MapPalette, val pin: Float, val size: Size)
}

/** AGSL aurora used as the glow brush (Android 13+). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class GlowShader {
    private val shader = RuntimeShader(
        """
        uniform float time;
        layout(color) uniform half4 c1;
        layout(color) uniform half4 c2;
        layout(color) uniform half4 c3;
        half4 main(float2 p) {
            float w = 0.5 + 0.5 * sin((p.x + p.y) * 0.010 - time * 1.8);
            float v = 0.5 + 0.5 * sin((p.x - p.y) * 0.007 + time * 1.1);
            half3 col = mix(mix(c1.rgb, c2.rgb, w), c3.rgb, v * 0.4);
            return half4(col, 1.0);
        }
        """.trimIndent(),
    )
    private val brush = ShaderBrush(shader)

    fun brush(time: Float, primary: Color): Brush {
        shader.setFloatUniform("time", time)
        shader.setColorUniform("c1", primary.toArgb())
        shader.setColorUniform("c2", AURORA_VIOLET)
        shader.setColorUniform("c3", AURORA_PINK)
        return brush
    }

    private companion object {
        val AURORA_VIOLET = Color(0xFF9B6BFA).toArgb()
        val AURORA_PINK = Color(0xFFF0609E).toArgb()
    }
}

/**
 * Pan + pinch (zoom focus = centroid of the fingers) with fling inertia, plus tap / double tap / long press.
 * Both detectors are keyed on the [controller] so they can never keep driving a stale camera, and the pan
 * detector sits outside the tap detector so a long press that fired (and consumes the rest of the gesture)
 * does not also drag the map.
 */
@Composable
private fun Modifier.mapGestures(
    controller: MapCameraController,
    onTap: (Offset) -> Unit,
    onLongPress: (Offset) -> Unit,
): Modifier {
    val slop = LocalViewConfiguration.current.touchSlop
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    return this
        .pointerInput(controller) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                controller.stop()
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var pastSlop = false
                var accumulated = Offset.Zero
                var maxPointers = 1
                var wasMoving = false
                do {
                    val event = awaitPointerEvent()
                    if (event.changes.any { it.isConsumed }) break
                    val pressed = event.changes.count { it.pressed }
                    maxPointers = max(maxPointers, pressed)
                    val zoom = event.calculateZoom()
                    val pan = event.calculatePan()
                    if (!pastSlop) {
                        accumulated += pan
                        pastSlop = accumulated.getDistance() > slop || abs(1f - zoom) > 0.02f || pressed > 1
                    }
                    if (pastSlop) {
                        if (!wasMoving) { controller.gesture(true); wasMoving = true }
                        if (zoom != 1f || pan != Offset.Zero) {
                            val centroid = event.calculateCentroid(useCurrent = false)
                            controller.transform(pan.x, pan.y, zoom, centroid.x, centroid.y)
                        }
                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                    }
                    event.changes.firstOrNull { it.id == down.id }?.let { if (it.pressed) tracker.addPosition(it.uptimeMillis, it.position) }
                } while (event.changes.any { it.pressed })
                if (pastSlop && maxPointers == 1) {
                    val v = tracker.calculateVelocity()
                    controller.fling(v.x, v.y)
                }
                if (wasMoving) controller.gesture(false)
            }
        }
        .pointerInput(controller) {
            detectTapGestures(
                onTap = { tap(it) },
                onLongPress = { longPress(it) },
                onDoubleTap = { controller.doubleTapZoom(it.x, it.y) },
            )
        }
}

@Composable
private fun rememberMapIcons(): MapIcons {
    val services = mapOf(
        ServiceType.INFO to rememberVectorPainter(Icons.Rounded.Info),
        ServiceType.FOOD to rememberVectorPainter(Icons.Rounded.Restaurant),
        ServiceType.LOUNGE to rememberVectorPainter(Icons.Rounded.Weekend),
        ServiceType.RESTROOM to rememberVectorPainter(Icons.Rounded.Wc),
        ServiceType.FIRST_AID to rememberVectorPainter(Icons.Rounded.MedicalServices),
        ServiceType.ENTRANCE to rememberVectorPainter(Icons.Rounded.Login),
        ServiceType.CHARGING to rememberVectorPainter(Icons.Rounded.BatteryChargingFull),
        ServiceType.ELEVATOR to rememberVectorPainter(Icons.Rounded.Elevator),
        ServiceType.ESCALATOR to rememberVectorPainter(Icons.Rounded.Escalator),
        ServiceType.CLOAKROOM to rememberVectorPainter(Icons.Rounded.Checkroom),
    )
    val booth = rememberVectorPainter(Icons.Rounded.Storefront)
    val stage = rememberVectorPainter(Icons.Rounded.Mic)
    val room = rememberVectorPainter(Icons.Rounded.Groups)
    return remember(services, booth, stage, room) { MapIcons(services, booth, stage, room) }
}

private const val TOUCH_SLOP_DP = 14f
private const val LEVEL_SLIDE_DP = 36f
