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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.nexus.expo.designsystem.theme.ShadersSupported
import com.nexus.expo.designsystem.theme.rememberShaderClock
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
 * The venue map: one gesture surface over separate drawing layers, so each kind of change redraws only what it
 * must.
 *
 * 1. *base*: scenery, route and the extruded objects in painter's order (scene space, camera transform),
 * 2. *glow*: at night the route again, wide and blurred, so it reads as light (only when there is a route),
 * 3. *labels*: district names, codes, names, logos, service badges, route chevrons, plan pins and the selection pin,
 * 4. *fx*: the few animated marks (live pulse, locate ripple) on their own layer, so an animation frame re-records a
 *    handful of circles instead of the whole venue.
 *
 * During a level switch the [outgoing] level is drawn under the new one; [levelShift] runs 0 → 1 and is only read
 * in the layer phase, so the cross-fade and the elevator-style slide never recompose. When [visible] is false
 * (another tab covers the map) nothing is drawn and nothing animates.
 *
 * The layers draw past the canvas on purpose (the panning texture keeps a margin around the viewport, the venue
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

    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .semantics { this.contentDescription = contentDescription }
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
    ) {
        val layers = LayerInputs(controller, palette, night, density, icons, white, strokes, shapes, rects, visible, floorTiles)
        if (outgoing != null) {
            LevelLayers(outgoing, layers, pinDrop = null) {
                val t = levelShift.value
                alpha = 1f - t
                translationY = slidePx * t * levelDirection
            }
        }
        LevelLayers(frame, layers, pinDrop = pinDrop.asState()) {
            if (outgoing != null) {
                val t = levelShift.value
                alpha = t
                translationY = -slidePx * (1f - t) * levelDirection
            }
        }
        val locating by remember(locate) { derivedStateOf { locate.progress.value < 1f } }
        if (visible && (frame.render.anyLive || locating)) {
            val pulse = rememberInfiniteTransition(label = "fx")
                .animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "pulse")
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { if (outgoing != null) alpha = levelShift.value }
                    .drawBehind {
                        val idx = locate.objectId?.let { frame.model.indexById[it] } ?: -1
                        drawFx(frame, controller.camera, palette, density, pulse.value, locate.progress.value, idx, strokes)
                    },
            )
        }
    }
}

/** What every layer of a level needs, grouped to keep the layer signature readable. */
private class LayerInputs(
    val controller: MapCameraController,
    val palette: MapPalette,
    val night: Float,
    val density: Float,
    val icons: MapIcons,
    val white: ColorFilter,
    val strokes: MapStrokes,
    val shapes: MapShapes,
    val rects: LabelRects,
    val visible: Boolean,
    val floorTiles: FloorTiles,
)

@Composable
private fun LevelLayers(frame: LevelFrame, l: LayerInputs, pinDrop: State<Float>?, layer: GraphicsLayerScope.() -> Unit) {
    val floors = rememberZoneFloors(frame.scene, l.floorTiles)
    val materials = remember(frame.scene, frame.render, l.palette) { ArchitectureMaterials(frame.scene, frame.render, l.palette) }
    val back = rememberGraphicsLayer()
    val hot = rememberGraphicsLayer()
    val front = rememberGraphicsLayer()
    val whole = rememberGraphicsLayer()
    val behind = rememberGraphicsLayer()
    val ahead = rememberGraphicsLayer()
    val base = remember(back, hot, front, whole, behind, ahead, l.density) { BaseLayer(back, hot, front, whole, behind, ahead, l.density) }
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer(layer)
            .drawBehind {
                if (l.visible) with(base) { draw(frame, l.controller.camera, l.palette, l.night, materials, floors) }
            },
    )
    if (pinDrop != null && l.night > 0.05f && frame.paths.route.isNotEmpty()) RouteGlow(frame, l, layer)
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer(layer)
            .drawBehind {
                if (l.visible) {
                    drawLabels(frame, l.controller.camera, l.palette, l.density, l.icons, l.white, l.shapes, l.strokes, l.rects,
                        pinDrop?.value ?: 1f)
                }
            },
    )
}

/**
 * Night glow under the route. On Android 13+ an AGSL shader paints it with a slowly drifting aurora of the brand
 * colours; the layer is blurred on Android 12+; older devices get the same wide strokes without blur, a bit fainter.
 */
@Composable
private fun RouteGlow(frame: LevelFrame, l: LayerInputs, layer: GraphicsLayerScope.() -> Unit) {
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val clock = rememberShaderClock(running = l.visible && ShadersSupported)
    val shader = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) GlowShader() else null }
    val solid = remember(l.palette.primary) { SolidColor(l.palette.primary) }
    val blurPx = 9f * l.density
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                layer()
                if (blur) renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
            }
            .drawBehind {
                if (!l.visible) return@drawBehind
                val brush: Brush = shader?.brush(clock.value, l.palette.primary) ?: solid
                drawRouteGlow(frame, l.controller.camera, l.strokes, brush, l.night * if (blur) 1f else 0.55f)
            },
    )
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
