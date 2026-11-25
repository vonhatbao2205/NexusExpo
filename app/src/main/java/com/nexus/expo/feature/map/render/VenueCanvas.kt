package com.nexus.expo.feature.map.render

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Elevator
import androidx.compose.material.icons.rounded.Escalator
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import com.nexus.expo.feature.map.ObjectStatus
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.HitTester
import com.nexus.expo.mapengine.Lod
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.ServiceType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.launch

/**
 * The venue map — **one** Canvas surface that draws all scenery and every interactive object.
 *
 * Layers per frame (back to front):
 * 1. scenery (site, lawns, water, plazas, corridors, hall floors) and line overlays (track, roofs, screens),
 * 2. the visitor's route,
 * 3. contact shadows, then extruded objects and trees in painter's order (back → front),
 * 4. screen-space labels, status chips, plan pins and the selection pulse.
 *
 * Geometry is projected/converted to [androidx.compose.ui.graphics.Path]s only when the projection or
 * heights change; pan & zoom just change the canvas transform.
 */
@Composable
fun VenueCanvas(
    scene: ProjectedScene,
    paths: ScenePaths,
    render: MapRenderModel,
    labels: MapLabels,
    controller: MapCameraController,
    night: Float,
    contentDescription: String,
    logos: Map<Int, androidx.compose.ui.graphics.ImageBitmap>,
    onTap: (Int?) -> Unit,
    onLongPress: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current.density
    val slop = LocalViewConfiguration.current.touchSlop
    val scope = rememberCoroutineScope()
    val currentScene by rememberUpdatedState(scene)
    val currentRender by rememberUpdatedState(render)
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val palette = remember(night) { MapPalette.blend(night) }

    val icons = ServiceIcons(
        info = rememberVectorPainter(Icons.Rounded.Info), food = rememberVectorPainter(Icons.Rounded.Restaurant),
        lounge = rememberVectorPainter(Icons.Rounded.Weekend), restroom = rememberVectorPainter(Icons.Rounded.Wc),
        firstAid = rememberVectorPainter(Icons.Rounded.MedicalServices), entrance = rememberVectorPainter(Icons.Rounded.Login),
        charging = rememberVectorPainter(Icons.Rounded.BatteryChargingFull), elevator = rememberVectorPainter(Icons.Rounded.Elevator),
        escalator = rememberVectorPainter(Icons.Rounded.Escalator),
    )
    val whiteTint = remember { ColorFilter.tint(Color.White) }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseT by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val dash by pulse.animateFloat(0f, 1f, infiniteRepeatable(tween(1200, easing = LinearEasing)), label = "dash")

    val hitTester = remember(scene) { HitTester(scene) }
    val hitTesterState by rememberUpdatedState(hitTester)

    Spacer(
        modifier
            .fillMaxSize()
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { p ->
                        val r = currentRender
                        val hit = hitTesterState.hitTest(p.x, p.y, controller.camera, 14f * density) { i ->
                            !r.filterActive || r.matches[i] || i == r.selectedIndex
                        }
                        tap(hit)
                    },
                    onLongPress = { p ->
                        val r = currentRender
                        hitTesterState.hitTest(p.x, p.y, controller.camera, 14f * density) { i -> !r.filterActive || r.matches[i] }
                            ?.let { longPress(it) }
                    },
                    onDoubleTap = { p ->
                        scope.launch {
                            val c = controller.camera
                            val target = c.zoomAround(p.x, p.y, 2.2f, controller.limits)
                            controller.animateTo(target, 420)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                // Pan + pinch-zoom (zoom focus = centroid of the fingers) with fling inertia.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    controller.stopAnimation()
                    val tracker = VelocityTracker()
                    var pastSlop = false
                    var accumulated = Offset.Zero
                    var maxPointers = 1
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        maxPointers = max(maxPointers, pressed)
                        if (event.changes.any { it.isConsumed }) break
                        val zoom = event.calculateZoom()
                        val pan = event.calculatePan()
                        if (!pastSlop) {
                            accumulated += pan
                            if (accumulated.getDistance() > slop || abs(1f - zoom) > 0.02f || pressed > 1) pastSlop = true
                        }
                        if (pastSlop) {
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (zoom != 1f || pan != Offset.Zero) {
                                controller.transform(pan.x, pan.y, zoom, centroid.x, centroid.y)
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        event.changes.firstOrNull()?.let { tracker.addPosition(it.uptimeMillis, it.position) }
                    } while (event.changes.any { it.pressed })
                    if (pastSlop && maxPointers == 1) {
                        val v = tracker.calculateVelocity()
                        scope.launch { controller.fling(v.x, v.y) }
                    }
                }
            }
            .drawBehind {
                drawMap(currentScene, paths, currentRender, labels, controller, palette, night, density, icons, whiteTint, pulseT, dash, logos)
            },
    )
}

class ServiceIcons(
    val info: VectorPainter, val food: VectorPainter, val lounge: VectorPainter, val restroom: VectorPainter,
    val firstAid: VectorPainter, val entrance: VectorPainter, val charging: VectorPainter, val elevator: VectorPainter,
    val escalator: VectorPainter,
) {
    fun of(t: ServiceType?): VectorPainter = when (t) {
        ServiceType.FOOD -> food; ServiceType.LOUNGE -> lounge; ServiceType.RESTROOM -> restroom
        ServiceType.FIRST_AID -> firstAid; ServiceType.ENTRANCE -> entrance; ServiceType.CHARGING -> charging
        ServiceType.ELEVATOR -> elevator; ServiceType.ESCALATOR -> escalator; else -> info
    }
}

private val labelRects = FloatArray(4 * 512)

@Suppress("LongParameterList", "CyclomaticComplexMethod")
private fun DrawScope.drawMap(
    scene: ProjectedScene,
    paths: ScenePaths,
    r: MapRenderModel,
    labels: MapLabels,
    controller: MapCameraController,
    p: MapPalette,
    night: Float,
    density: Float,
    icons: ServiceIcons,
    whiteTint: ColorFilter,
    pulseT: Float,
    dash: Float,
    logos: Map<Int, androidx.compose.ui.graphics.ImageBitmap>,
) {
    val cam = controller.camera
    val inv = 1f / cam.scale
    val model = r.model
    drawRect(p.backdrop)

    withTransform({
        translate(cam.offsetX, cam.offsetY)
        scale(cam.scale, cam.scale, Offset.Zero)
    }) {
        // ── 1. scenery ─────────────────────────────────────────────
        paths.ghost.forEachIndexed { i, path ->
            val kind = scene.ghost[i].first.kind
            drawPath(path, if (kind == DecorKind.SITE) p.site.copy(alpha = 0.55f) else p.floor.copy(alpha = 0.35f))
            if (kind == DecorKind.FLOOR) drawPath(path, p.outline.copy(alpha = 0.25f), style = Stroke(1f * density * inv))
        }
        paths.ground.forEachIndexed { i, path ->
            val d = scene.ground[i].first.decor
            val zoneId = d.zoneId
            val color = when {
                d.kind == DecorKind.FLOOR && zoneId == "GAMING" -> p.gamingFloor
                d.kind == DecorKind.FLOOR && zoneId != null -> lerp(p.floor, r.zoneColorOf(zoneId), 0.06f + 0.05f * night)
                else -> p.ground(d.kind)
            }
            drawPath(path, color)
            if (d.kind == DecorKind.FLOOR && zoneId != null && d.levelId == 1) {
                drawPath(path, r.zoneColorOf(zoneId).copy(alpha = 0.75f), style = Stroke(1.6f * density * inv, join = StrokeJoin.Round))
            }
            if (d.kind == DecorKind.ROOF && d.label != null) {
                drawPath(path, p.outline.copy(alpha = 0.6f), style = Stroke(1.2f * density * inv))
            }
        }
        paths.overlays.forEachIndexed { i, path ->
            when (scene.overlays[i].first.kind) {
                DecorKind.TRACK -> {
                    drawPath(path, p.track, style = Stroke(4.6f, join = StrokeJoin.Round))
                    drawPath(path, p.trackLine, style = Stroke(0.35f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f, 2.2f))))
                }
                DecorKind.SCREEN -> drawPath(path, p.screen, style = Stroke(1.1f, cap = StrokeCap.Round))
                else -> drawPath(path, p.outline.copy(alpha = 0.55f), style = Stroke(0.35f))
            }
        }

        // ── 2. route ───────────────────────────────────────────────
        if (paths.route.isNotEmpty()) {
            val casing = Stroke(9f * density * inv, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val line = Stroke(
                5f * density * inv, cap = StrokeCap.Round, join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * density * inv, 7f * density * inv), -dash * 17f * density * inv),
            )
            for (path in paths.route) {
                drawPath(path, Color.White.copy(alpha = 0.9f - 0.5f * night), style = casing)
                drawPath(path, ROUTE, style = line)
            }
        }

        // ── 3. objects ─────────────────────────────────────────────
        val hairline = Stroke(0.9f * density * inv, join = StrokeJoin.Round)
        scene.items.forEachIndexed { idx, item ->
            val k = item.objectIndex
            if (k < 0 || item.faces.isEmpty() || item.faces[0].role != FaceRole.SHADOW) return@forEachIndexed
            val path = paths.faces[idx][0] ?: return@forEachIndexed
            drawPath(path, p.shadow, alpha = r.alpha[k])
        }
        scene.items.forEachIndexed { idx, item ->
            val k = item.objectIndex
            val facePaths = paths.faces[idx]
            if (k < 0) {
                val d = item.decor ?: return@forEachIndexed
                if (d.kind == DecorKind.TREE) {
                    val s = item.faces[0].points
                    drawOval(p.treeShadow, Offset(s[0] - s[2], s[1] - s[3]), Size(s[2] * 2, s[3] * 2))
                    val c = item.faces[1].points
                    drawCircle(p.tree, c[2], Offset(c[0], c[1]))
                    drawCircle(lerp(p.tree, Color.White, 0.22f - 0.15f * night), c[2] * 0.55f, Offset(c[0] - c[2] * 0.25f, c[1] - c[2] * 0.3f))
                } else {
                    item.faces.forEachIndexed { f, face ->
                        val path = facePaths[f] ?: return@forEachIndexed
                        when (face.role) {
                            FaceRole.SIDE -> drawPath(path, p.ringSide.shade(face.shade), alpha = 0.95f)
                            FaceRole.TOP -> drawPath(path, p.ring, alpha = 0.95f)
                            else -> Unit
                        }
                    }
                }
                return@forEachIndexed
            }
            val a = r.alpha[k]
            var topIndex = -1
            item.faces.forEachIndexed { f, face ->
                val path = facePaths[f] ?: return@forEachIndexed
                when (face.role) {
                    FaceRole.SHADOW -> Unit
                    FaceRole.SIDE -> drawPath(path, r.side[k].shade(face.shade), alpha = a)
                    FaceRole.TOP -> { drawPath(path, r.top[k], alpha = a); topIndex = f }
                    FaceRole.CAP -> drawPath(path, r.top[k].shade(face.shade), alpha = a)
                }
            }
            if (topIndex < 0) return@forEachIndexed
            val top = facePaths[topIndex]!!
            when (r.status[k]) {
                ObjectStatus.FULL -> if (r.matches[k]) clipPath(top) {
                    val b = item.bounds
                    val step = 1.7f
                    var x = b.left - b.height
                    val hatch = Stroke(0.32f)
                    while (x < b.right) {
                        drawLine(Color.Black.copy(alpha = 0.22f), Offset(x, b.bottom), Offset(x + b.height, b.top), hatch.width)
                        x += step
                    }
                }
                ObjectStatus.LIMITED -> if (r.matches[k]) drawPath(top, LIMITED, style = Stroke(1.8f * density * inv, join = StrokeJoin.Round))
                ObjectStatus.CLOSED -> drawPath(top, Color.Black.copy(alpha = 0.35f), alpha = a, style = Stroke(
                    0.9f * density * inv, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * density * inv, 2.5f * density * inv)),
                ))
                ObjectStatus.OPEN -> Unit
            }
            if (r.status[k] != ObjectStatus.CLOSED) {
                drawPath(top, lerp(p.outline, r.zone[k], night * 0.8f), alpha = a * 0.9f, style = hairline)
            }
            if (k == r.selectedIndex) {
                drawPath(top, Color.White, style = Stroke(5f * density * inv, join = StrokeJoin.Round))
                drawPath(top, SELECT, style = Stroke(2.4f * density * inv, join = StrokeJoin.Round))
            }
        }
    }

    // ── 4. screen-space overlay ───────────────────────────────────
    drawOverlay(scene, r, labels, controller, p, night, density, icons, whiteTint, pulseT, logos)
}

private val ROUTE = Color(0xFF3B4BFF)
private val SELECT = Color(0xFF3B4BFF)
private val LIMITED = Color(0xFFF59E0B)
private val FULL_RED = Color(0xFFE5484D)
private val LIVE_RED = Color(0xFFFF2E57)

@Suppress("LongParameterList", "CyclomaticComplexMethod")
private fun DrawScope.drawOverlay(
    scene: ProjectedScene,
    r: MapRenderModel,
    labels: MapLabels,
    controller: MapCameraController,
    p: MapPalette,
    night: Float,
    density: Float,
    icons: ServiceIcons,
    whiteTint: ColorFilter,
    pulseT: Float,
    logos: Map<Int, androidx.compose.ui.graphics.ImageBitmap>,
) {
    val cam = controller.camera
    val lod = Lod.of(cam.scale, density)
    val w = size.width
    val h = size.height
    var placed = 0
    val halo = Shadow(p.labelHalo, Offset.Zero, 6f * density)

    fun free(l: Float, t: Float, rr: Float, b: Float): Boolean {
        for (i in 0 until placed) {
            val o = i * 4
            if (l < labelRects[o + 2] && rr > labelRects[o] && t < labelRects[o + 3] && b > labelRects[o + 1]) return false
        }
        return true
    }
    fun claim(l: Float, t: Float, rr: Float, b: Float) {
        if (placed * 4 + 3 >= labelRects.size) return
        val o = placed * 4
        labelRects[o] = l; labelRects[o + 1] = t; labelRects[o + 2] = rr; labelRects[o + 3] = b
        placed++
    }

    // selection pulse + plan pins first (they reserve space)
    val sel = r.selectedIndex
    if (sel >= 0) {
        val item = scene.objectItems[sel]
        if (item != null) {
            val x = cam.toScreenX(item.anchorX); val y = cam.toScreenY(item.anchorY)
            val rad = (14f + 26f * pulseT) * density
            drawCircle(SELECT.copy(alpha = 0.35f * (1f - pulseT)), rad, Offset(x, y))
            drawCircle(SELECT.copy(alpha = 0.9f * (1f - pulseT)), rad, Offset(x, y), style = Stroke(1.5f * density))
        }
    }
    for (k in r.planOrder.indices) {
        val n = r.planOrder[k]
        if (n <= 0) continue
        val item = scene.objectItems[k] ?: continue
        val x = cam.toScreenX(item.anchorX)
        val y = cam.toScreenY(item.anchorY) - 14f * density
        if (x < -40 || y < -40 || x > w + 40 || y > h + 40) continue
        val rad = 11f * density
        drawLine(Color.Black.copy(alpha = 0.35f), Offset(x, y + rad), Offset(x, y + rad + 6f * density), 1.5f * density)
        drawCircle(Color.White, rad + 2f * density, Offset(x, y))
        drawCircle(ROUTE, rad, Offset(x, y))
        val t = labels.pin(n)
        drawText(t, Color.White, Offset(x - t.size.width / 2f, y - t.size.height / 2f))
        claim(x - rad, y - rad, x + rad, y + rad + 6f * density)
    }

    // zone titles at overview
    if (lod == Lod.OVERVIEW) {
        for ((zone, t) in labels.zones) {
            val ax = scene.projection.sceneX(zone.labelAnchor.x, zone.labelAnchor.y)
            val ay = scene.projection.sceneY(zone.labelAnchor.x, zone.labelAnchor.y, 0f)
            val x = cam.toScreenX(ax) - t.size.width / 2f
            val y = cam.toScreenY(ay) - t.size.height / 2f
            if (x > w || y > h || x + t.size.width < 0 || y + t.size.height < 0) continue
            val padH = 10f * density; val padV = 5f * density
            if (!free(x - padH - 8f * density, y - padV, x + t.size.width + padH, y + t.size.height + padV)) continue
            val zc = r.zoneColorOf(zone.id)
            drawRoundRect(p.labelHalo, Offset(x - padH - 8f * density, y - padV), Size(t.size.width + padH * 2 + 8f * density, t.size.height + padV * 2), CornerRadius(50f * density))
            drawCircle(zc, 4f * density, Offset(x - 6f * density, y + t.size.height / 2f))
            drawText(t, p.label, Offset(x + 2f * density, y))
            claim(x - padH - 8f * density, y - padV, x + t.size.width + padH, y + t.size.height + padV)
        }
    }

    // object labels, front-most first so nearer labels win collisions
    for (idx in scene.items.indices.reversed()) {
        val item = scene.items[idx]
        val k = item.objectIndex
        if (k < 0) continue
        if (r.filterActive && !r.matches[k] && k != sel) continue
        val o = r.model.objects[k]
        val ax = cam.toScreenX(item.anchorX)
        val ay = cam.toScreenY(item.anchorY)
        if (ax < -60 || ay < -60 || ax > w + 60 || ay > h + 60) continue
        val screenW = (item.bounds.right - item.bounds.left) * cam.scale
        val isStage = o.kind == ObjectKind.HALL || o.kind == ObjectKind.STAGE
        var cursorY = ay

        if (r.live[k] && lod == Lod.OVERVIEW && isStage) {
            val rad = 4.5f * density
            drawCircle(LIVE_RED.copy(alpha = 0.35f * (1f - pulseT)), rad * (1.5f + 2f * pulseT), Offset(ax, ay))
            drawCircle(Color.White, rad + 1.5f * density, Offset(ax, ay))
            drawCircle(LIVE_RED, rad, Offset(ax, ay))
        } else if (r.live[k] && (isStage || lod != Lod.OVERVIEW)) {
            val t = labels.live
            val pw = t.size.width + 12f * density; val ph = t.size.height + 4f * density
            val gl = 30f * density * (0.8f + 0.4f * pulseT)
            if (night > 0.05f) drawCircle(Brush.radialGradient(listOf(LIVE_RED.copy(alpha = 0.45f * night), Color.Transparent), Offset(ax, ay), gl), gl, Offset(ax, ay))
            val lx = ax - pw / 2f; val ly = ay - ph - 16f * density
            drawRoundRect(LIVE_RED, Offset(lx, ly), Size(pw, ph), CornerRadius(ph / 2f))
            drawCircle(Color.White.copy(alpha = 0.6f + 0.4f * pulseT), 2f * density, Offset(lx + 5f * density, ly + ph / 2f))
            drawText(t, Color.White, Offset(lx + 8f * density, ly + 2f * density))
            claim(lx, ly, lx + pw, ly + ph)
        }

        when {
            o.kind == ObjectKind.SERVICE -> {
                if (lod == Lod.OVERVIEW && o.serviceType != ServiceType.ENTRANCE) continue
                val rad = (if (lod == Lod.DETAIL) 12f else 9.5f) * density
                if (!free(ax - rad, ay - rad, ax + rad, ay + rad)) continue
                drawCircle(Color.White, rad + 1.5f * density, Offset(ax, ay))
                drawCircle(p.service, rad, Offset(ax, ay))
                val s = rad * 1.15f
                translate(ax - s / 2f, ay - s / 2f) { with(icons.of(o.serviceType)) { draw(Size(s, s), colorFilter = whiteTint) } }
                claim(ax - rad, ay - rad, ax + rad, ay + rad)
                if (lod == Lod.DETAIL) {
                    val t = labels.name[k]
                    val lx = ax - t.size.width / 2f; val ly = ay + rad + 3f * density
                    if (free(lx, ly, lx + t.size.width, ly + t.size.height)) {
                        drawText(t, p.label, Offset(lx, ly), shadow = halo)
                        claim(lx, ly, lx + t.size.width, ly + t.size.height)
                    }
                }
            }
            isStage -> {
                if (lod == Lod.OVERVIEW && o.id != "CORE-HALL") continue
                val t = labels.name[k]
                val lx = ax - t.size.width / 2f; val ly = cursorY - t.size.height / 2f
                if (!free(lx, ly, lx + t.size.width, ly + t.size.height)) continue
                drawText(t, p.label, Offset(lx, ly), shadow = halo)
                claim(lx, ly, lx + t.size.width, ly + t.size.height)
            }
            else -> {
                if (lod == Lod.OVERVIEW && k != sel) continue
                val code = labels.code[k]
                val showName = lod == Lod.DETAIL && screenW > 44f * density
                if (screenW < 15f * density && k != sel) continue
                val logo = if (showName) logos[k] else null
                if (logo != null) {
                    // exhibitor logo "sign" standing on the booth
                    val s = 26f * density
                    val lx = ax - s / 2f; val ly = cursorY - s - 10f * density
                    if (free(lx, ly, lx + s, ly + s)) {
                        drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(lx, ly + 1.5f * density), Size(s, s), CornerRadius(7f * density))
                        drawRoundRect(Color.White, Offset(lx, ly), Size(s, s), CornerRadius(7f * density))
                        val pad = (3f * density).toInt()
                        drawImage(
                            logo,
                            dstOffset = androidx.compose.ui.unit.IntOffset(lx.toInt() + pad, ly.toInt() + pad),
                            dstSize = androidx.compose.ui.unit.IntSize(s.toInt() - pad * 2, s.toInt() - pad * 2),
                        )
                        claim(lx, ly, lx + s, ly + s)
                        cursorY += 6f * density
                    }
                }
                if (showName) {
                    val t = labels.name[k]
                    val total = t.size.height + code.size.height
                    val lx = ax - t.size.width / 2f; val ly = cursorY - total / 2f
                    if (free(lx, ly, lx + t.size.width, ly + total)) {
                        drawText(code, r.zone[k].shade(0.75f + night * 0.6f), Offset(ax - code.size.width / 2f, ly), shadow = halo)
                        drawText(t, p.label, Offset(lx, ly + code.size.height), shadow = halo)
                        claim(lx, ly, lx + t.size.width, ly + total)
                        cursorY = ly + total
                    }
                } else {
                    val lx = ax - code.size.width / 2f; val ly = cursorY - code.size.height / 2f
                    if (free(lx, ly, lx + code.size.width, ly + code.size.height)) {
                        drawText(code, p.label, Offset(lx, ly), shadow = halo)
                        claim(lx, ly, lx + code.size.width, ly + code.size.height)
                    }
                }
                if (lod != Lod.OVERVIEW) {
                    // status / favourite markers in the top-right corner of the object
                    val cx = min(ax + screenW * 0.32f, ax + 26f * density)
                    val cy = ay - 9f * density
                    if (r.status[k] == ObjectStatus.FULL) drawCircle(FULL_RED, 4f * density, Offset(cx, cy))
                    if (r.status[k] == ObjectStatus.LIMITED) drawCircle(LIMITED, 4f * density, Offset(cx, cy))
                    if (r.favorite[k]) drawCircle(Color(0xFFFF5C8A), 3.5f * density, Offset(cx - 10f * density, cy))
                }
            }
        }
    }
}

private fun MapRenderModel.zoneColorOf(zoneId: String): Color = zoneColors[zoneId] ?: Color.Gray
