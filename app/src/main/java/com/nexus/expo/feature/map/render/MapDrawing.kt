package com.nexus.expo.feature.map.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.nexus.expo.feature.map.ObjectStatus
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.FaceRole
import com.nexus.expo.mapengine.Lod
import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.ServiceType
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Icons painted on the canvas: one per service type plus the kinds shown in the selection pin. */
class MapIcons(
    private val services: Map<ServiceType, VectorPainter>,
    val booth: VectorPainter,
    val stage: VectorPainter,
    val room: VectorPainter,
) {
    fun service(t: ServiceType?): VectorPainter = services[t ?: ServiceType.INFO] ?: services.getValue(ServiceType.INFO)

    fun of(kind: ObjectKind, t: ServiceType?): VectorPainter = when (kind) {
        ObjectKind.BOOTH, ObjectKind.PAVILION -> booth
        ObjectKind.HALL, ObjectKind.STAGE -> stage
        ObjectKind.MEETING_ROOM -> room
        ObjectKind.SERVICE -> service(t)
    }
}

/**
 * Strokes whose width is fixed on screen. Geometry is drawn in scene units under the camera transform, so the
 * widths are divided by the zoom; they are rebuilt only when the zoom changes, never while panning.
 */
internal class MapStrokes(val density: Float) {
    private var scale = Float.NaN
    var hair = Stroke(1f); private set
    var edge = Stroke(1f); private set
    var zoneEdge = Stroke(1f); private set
    var limited = Stroke(1f); private set
    var closed = Stroke(1f); private set
    var dashed = Stroke(1f); private set
    var selectCasing = Stroke(1f); private set
    var select = Stroke(1f); private set
    var routeCasing = Stroke(1f); private set
    var route = Stroke(1f); private set
    var glowWide = Stroke(1f); private set
    var glowCore = Stroke(1f); private set
    val track = Stroke(4.4f, join = StrokeJoin.Round)
    val trackLine = Stroke(0.28f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.2f, 2.2f)))
    val screen = Stroke(1.1f, cap = StrokeCap.Round)
    val chevron = Stroke(1.9f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ring = Stroke(1.8f * density)
    private var haloColor = Color.Unspecified
    private var haloShadow = Shadow()

    /** Soft halo under stand names so they stay legible over roofs, walls and floors (rebuilt when [color] changes). */
    fun halo(color: Color): Shadow {
        if (color != haloColor) {
            haloColor = color
            haloShadow = Shadow(color, Offset.Zero, blurRadius = 2.6f * density)
        }
        return haloShadow
    }

    fun update(cameraScale: Float) {
        if (cameraScale == scale) return
        scale = cameraScale
        val px = density / cameraScale
        hair = Stroke(0.8f * px, join = StrokeJoin.Round)
        edge = Stroke(1.2f * px, join = StrokeJoin.Round)
        zoneEdge = Stroke(1.5f * px, join = StrokeJoin.Round)
        limited = Stroke(2.2f * px, join = StrokeJoin.Round)
        closed = Stroke(1f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5f * px, 2.5f * px)))
        dashed = Stroke(1f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 3f * px)))
        selectCasing = Stroke(5.5f * px, join = StrokeJoin.Round)
        select = Stroke(2.6f * px, join = StrokeJoin.Round)
        routeCasing = Stroke(8.5f * px, cap = StrokeCap.Round, join = StrokeJoin.Round)
        route = Stroke(5f * px, cap = StrokeCap.Round, join = StrokeJoin.Round)
        glowWide = Stroke(18f * px, cap = StrokeCap.Round, join = StrokeJoin.Round)
        glowCore = Stroke(9f * px, cap = StrokeCap.Round, join = StrokeJoin.Round)
    }
}

/** Screen rectangles already taken by labels this frame (collision avoidance without allocation). */
internal class LabelRects {
    private val rects = FloatArray(4 * 640)
    private var count = 0

    fun reset() { count = 0 }

    fun free(l: Float, t: Float, r: Float, b: Float): Boolean {
        for (i in 0 until count) {
            val o = i * 4
            if (l < rects[o + 2] && r > rects[o] && t < rects[o + 3] && b > rects[o + 1]) return false
        }
        return true
    }

    fun claim(l: Float, t: Float, r: Float, b: Float) {
        if (count * 4 + 3 >= rects.size) return
        val o = count * 4
        rects[o] = l; rects[o + 1] = t; rects[o + 2] = r; rects[o + 3] = b
        count++
    }
}

/** Shapes drawn in screen space, built once per density. */
internal class MapShapes(density: Float) {
    /** Teardrop pin with its tip at (0, 0) and a head of radius 15 dp. */
    val pin = Path().apply {
        val r = 15f * density
        val cy = -r * 2.15f
        moveTo(0f, 0f)
        cubicTo(-r * 0.25f, -r * 0.55f, -r, cy + r * 0.62f, -r, cy)
        cubicTo(-r, cy - r * 0.55f, -r * 0.55f, cy - r, 0f, cy - r)
        cubicTo(r * 0.55f, cy - r, r, cy - r * 0.55f, r, cy)
        cubicTo(r, cy + r * 0.62f, r * 0.25f, -r * 0.55f, 0f, 0f)
        close()
    }
    val pinHeadY = -15f * density * 2.15f
    /** Direction chevron pointing along +x. */
    val chevron = Path().apply {
        moveTo(-2.6f * density, -3.2f * density)
        lineTo(1.6f * density, 0f)
        lineTo(-2.6f * density, 3.2f * density)
    }
}

private val LIMITED = Color(0xFFF5A524)
private val FULL_RED = Color(0xFFE5484D)
private val LIVE_RED = Color(0xFFFF2E63)
private val FAVOURITE = Color(0xFFFF5C8A)

internal fun MapRenderModel.zoneColorOf(zoneId: String?): Color = zoneId?.let { zoneColors[it] } ?: Color.Gray

// ───────────────────────────── base layer (scene space) ─────────────────────────────

/** Scenery, route and extruded objects in painter's order, all under the camera transform. */
internal fun DrawScope.drawBase(frame: LevelFrame, cam: Camera, p: MapPalette, night: Float, st: MapStrokes, materials: ArchitectureMaterials) {
    val scene = frame.scene
    val paths = frame.paths
    val r = frame.render
    st.update(cam.scale)
    drawRect(p.backdrop)
    withTransform({
        translate(cam.offsetX, cam.offsetY)
        scale(cam.scale, cam.scale, Offset.Zero)
    }) {
        for (i in paths.ghost.indices) {
            val path = paths.ghost[i]
            if (scene.ghost[i].first.kind == DecorKind.SITE) drawPath(path, p.site, alpha = 0.75f)
            else {
                drawPath(path, p.floor, alpha = 0.5f)
                drawPath(path, p.outline, alpha = 0.7f, style = st.hair)
            }
        }
        for (i in paths.ground.indices) {
            val d = scene.ground[i].first.decor
            val path = paths.ground[i]
            val zone = d.zoneId
            when (d.kind) {
                DecorKind.SITE -> {
                    drawPath(path, p.site)
                    drawPath(path, p.siteEdge, style = st.edge)
                }
                DecorKind.FLOOR -> {
                    val zc = r.zoneColorOf(zone)
                    val fill = when (zone) {
                        "GAMING" -> p.gamingFloor
                        "CONFERENCE" -> p.deck
                        else -> lerp(p.floor, zc, 0.05f + 0.06f * night)
                    }
                    drawPath(path, fill)
                    if (d.levelId == 1 && zone != null) drawPath(path, zc, alpha = 0.6f, style = st.zoneEdge)
                    else drawPath(path, p.outline, style = st.hair)
                }
                DecorKind.CORRIDOR -> {
                    drawPath(path, p.walkway)
                    drawPath(path, p.walkwayEdge, style = st.hair)
                }
                DecorKind.PLAZA -> drawPath(path, when (zone) {
                    null -> p.plaza
                    "GAMING" -> lerp(p.gamingFloor, Color.White, 0.08f)
                    else -> lerp(p.floor, r.zoneColorOf(zone), 0.12f)
                })
                DecorKind.BRIDGE -> {
                    drawPath(path, p.bridge)
                    drawPath(path, p.ringSide, alpha = 0.35f, style = st.hair)
                }
                DecorKind.LAWN -> drawPath(path, p.lawn)
                DecorKind.WATER -> drawPath(path, p.water)
                DecorKind.PLANTER, DecorKind.TREE -> {
                    drawPath(path, p.planter)
                    drawPath(path, p.planterEdge, style = st.hair)
                }
                DecorKind.ROOF -> {
                    drawPath(path, p.plaza, alpha = 0.55f)
                    drawPath(path, p.outline, style = st.dashed)
                }
                else -> drawPath(path, p.plaza)
            }
        }
        for (i in paths.overlays.indices) {
            val path = paths.overlays[i]
            when (scene.overlays[i].first.kind) {
                DecorKind.TRACK -> {
                    drawPath(path, p.track, style = st.track)
                    drawPath(path, p.trackLine, style = st.trackLine)
                }
                DecorKind.SCREEN -> drawPath(path, p.screen, style = st.screen)
                else -> drawPath(path, p.roofLine, style = st.hair)
            }
        }
        // the visitor's route, under the buildings
        for (path in paths.route) {
            drawPath(path, p.routeCasing, alpha = 0.95f, style = st.routeCasing)
            drawPath(path, p.primary, style = st.route)
        }
        // halo on the floor under the selection
        val sel = r.selectedIndex
        if (sel >= 0) {
            val item = scene.objectItems[sel]
            if (item != null) {
                val rx = (item.bounds.right - item.bounds.left) * 0.5f + 4f
                val ry = rx * scene.projection.cosTilt
                val cx = item.floorX
                val cy = item.floorY
                drawOval(p.primary, Offset(cx - rx * 1.25f, cy - ry * 1.25f), Size(rx * 2.5f, ry * 2.5f), alpha = 0.10f)
                drawOval(p.primary, Offset(cx - rx, cy - ry), Size(rx * 2f, ry * 2f), alpha = 0.14f)
            }
        }
        val shadowAlpha = 0.11f + 0.25f * night
        for (idx in scene.items.indices) {
            val item = scene.items[idx]
            if (item.faces.isEmpty() || item.faces[0].role != FaceRole.SHADOW) continue
            val k = item.objectIndex
            drawPath(paths.faces[idx][0], p.shadow, alpha = shadowAlpha * (if (k >= 0) r.alpha[k] else 0.8f))
        }
        val tilted = scene.projection.isTilted
        val dressing = frame.dressing
        // roof decals appear once they are about 12 dp wide on screen
        val minDecal = MIN_DECAL_DP * st.density / cam.scale
        val dayPlate = Color.White.copy(alpha = 0.9f)
        // visible part of the scene: decals off screen are skipped (paths are cheap, bitmap draws are not)
        val viewL = cam.toSceneX(0f); val viewR = cam.toSceneX(size.width)
        val viewT = cam.toSceneY(0f); val viewB = cam.toSceneY(size.height)
        for (idx in scene.items.indices) {
            val item = scene.items[idx]
            val k = item.objectIndex
            val fp = paths.faces[idx]
            if (k < 0) {                       // the Ring rim
                for (f in item.faces.indices) {
                    val face = item.faces[f]
                    when (face.role) {
                        FaceRole.SIDE -> drawPath(fp[f], p.ringSide.shade(face.shade))
                        FaceRole.TOP -> drawPath(fp[f], p.ring)
                        else -> Unit
                    }
                }
                continue
            }
            val a = r.alpha[k]
            var top = -1
            val bands = dressing.fascia[idx]
            for (f in item.faces.indices) {
                val face = item.faces[f]
                when (face.role) {
                    FaceRole.SHADOW -> Unit
                    FaceRole.SIDE -> {
                        drawPath(fp[f], r.side[k].shade(face.shade), alpha = a)
                        val band = bands?.get(f)
                        if (band != null && r.status[k] != ObjectStatus.CLOSED) drawPath(band, dressing.fasciaColor(k, face.shade, night), alpha = a)
                    }
                    FaceRole.TOP -> { drawPath(fp[f], r.top[k], alpha = a); top = f }
                    FaceRole.CAP -> drawPath(fp[f], r.top[k], alpha = a)
                    FaceRole.SHELL, FaceRole.GLASS -> drawPath(fp[f], requireNotNull(materials.glazing[k]), alpha = a)
                    FaceRole.RIB -> drawPath(fp[f], p.glassGlint, alpha = 0.66f * a)
                    FaceRole.SEAT -> drawPath(fp[f], if (face.shade < 1f) materials.seat[k] else r.top[k], alpha = a)
                    FaceRole.AISLE -> drawPath(fp[f], materials.aisle[k], alpha = a)
                }
            }
            if (top < 0) continue
            val topPath = fp[top]
            when (r.status[k]) {
                ObjectStatus.FULL -> if (r.matches[k]) clipPath(topPath) {
                    val b = item.bounds
                    var x = b.left - b.height
                    while (x < b.right) {
                        drawLine(p.shadow, Offset(x, b.bottom), Offset(x + b.height, b.top), 0.3f, alpha = 0.22f)
                        x += 1.6f
                    }
                }
                ObjectStatus.LIMITED -> if (r.matches[k]) drawPath(topPath, LIMITED, style = st.limited)
                ObjectStatus.CLOSED -> drawPath(topPath, p.labelSoft, alpha = 0.55f * a, style = st.closed)
                ObjectStatus.OPEN -> Unit
            }
            if (k == sel) {
                drawPath(topPath, Color.White, style = st.selectCasing)
                drawPath(topPath, p.primary, style = st.select)
            } else if (r.status[k] != ObjectStatus.CLOSED) {
                if (tilted) drawPath(topPath, p.topEdge, alpha = a, style = st.hair)
                else drawPath(topPath, r.side[k], alpha = 0.55f * a, style = st.hair)
            }
            val ib = item.bounds
            if (dressing.showsDecal(k, minDecal) && ib.right > viewL && ib.left < viewR && ib.bottom > viewT && ib.top < viewB) {
                val logo = frame.logos[k]
                if (logo != null) {
                    // by day a faint panel, by night a lit sign; on the saturated selected roof a white panel
                    val plate = if (k == sel) Color.White.copy(alpha = 0.92f)
                        else lerp(dayPlate, lerp(Color.White, dressing.brand[k], 0.10f).copy(alpha = 0.92f), night)
                    dressing.drawDecal(this, k, logo, if (r.status[k] == ObjectStatus.CLOSED) a * 0.5f else a, plate)
                }
            }
        }
    }
}

/** Roof decals are drawn from this on-screen width (dp) up. */
internal const val MIN_DECAL_DP = 12f

// ───────────────────────────── night glow (scene space, own layer) ─────────────────────────────

/** The route drawn wide and bright; its layer is blurred (API 31+) so it reads as light on the night plan. */
internal fun DrawScope.drawRouteGlow(frame: LevelFrame, cam: Camera, st: MapStrokes, brush: Brush, strength: Float) {
    if (frame.paths.route.isEmpty() || strength <= 0f) return
    st.update(cam.scale)
    withTransform({
        translate(cam.offsetX, cam.offsetY)
        scale(cam.scale, cam.scale, Offset.Zero)
    }) {
        for (path in frame.paths.route) {
            drawPath(path, brush, alpha = 0.55f * strength, style = st.glowWide)
            drawPath(path, brush, alpha = 0.85f * strength, style = st.glowCore)
        }
    }
}

// ───────────────────────────── labels (screen space) ─────────────────────────────

@Suppress("LongParameterList", "CyclomaticComplexMethod", "LongMethod")
internal fun DrawScope.drawLabels(
    frame: LevelFrame,
    cam: Camera,
    p: MapPalette,
    density: Float,
    icons: MapIcons,
    white: ColorFilter,
    shapes: MapShapes,
    st: MapStrokes,
    rects: LabelRects,
    pinDrop: Float,
) {
    val scene = frame.scene
    val r = frame.render
    val labels = frame.labels
    val model = r.model
    val lod = Lod.of(cam.scale, density)
    val w = size.width
    val h = size.height
    rects.reset()

    // direction chevrons along the route, about every 46 dp
    val marks = frame.routeMarks
    var lastX = Float.NaN
    var lastY = Float.NaN
    var m = 0
    while (m < marks.size) {
        val x = cam.toScreenX(marks[m]); val y = cam.toScreenY(marks[m + 1])
        if (x > -20 && y > -20 && x < w + 20 && y < h + 20 &&
            (lastX.isNaN() || hypot(x - lastX, y - lastY) > 46f * density)
        ) {
            withTransform({ translate(x, y); rotate(marks[m + 2], Offset.Zero) }) {
                drawPath(shapes.chevron, Color.White, style = st.chevron)
            }
            lastX = x; lastY = y
        }
        m += 3
    }

    // selection pin first: it must never be hidden by other labels
    val sel = r.selectedIndex
    if (sel >= 0) {
        val item = scene.objectItems[sel]
        if (item != null) drawSelectionPin(frame, sel, cam.toScreenX(item.anchorX), cam.toScreenY(item.anchorY), p, density, icons, shapes, rects, pinDrop)
    }

    // plan stops: numbered discs on the route colour
    for (k in r.planOrder.indices) {
        val n = r.planOrder[k]
        if (n <= 0 || k == sel) continue
        val item = scene.objectItems[k] ?: continue
        val x = cam.toScreenX(item.anchorX)
        val y = cam.toScreenY(item.anchorY) - 13f * density
        if (x < -40 || y < -40 || x > w + 40 || y > h + 40) continue
        val rad = 11f * density
        drawCircle(p.shadow, rad + 3f * density, Offset(x, y + 1.5f * density), alpha = 0.16f)
        drawCircle(Color.White, rad + 2f * density, Offset(x, y))
        drawCircle(p.primary, rad, Offset(x, y))
        val t = labels.pin(n)
        drawText(t, Color.White, Offset(x - t.size.width / 2f, y - t.size.height / 2f))
        rects.claim(x - rad, y - rad, x + rad, y + rad)
    }

    // district names at overview
    if (lod == Lod.OVERVIEW) {
        for ((zone, t) in labels.zones) {
            val ax = scene.projection.sceneX(zone.labelAnchor.x, zone.labelAnchor.y)
            val ay = scene.projection.sceneY(zone.labelAnchor.x, zone.labelAnchor.y, 0f)
            val x = cam.toScreenX(ax) - t.size.width / 2f
            val y = cam.toScreenY(ay) - t.size.height / 2f
            if (x > w || y > h || x + t.size.width < 0 || y + t.size.height < 0) continue
            val padH = 9f * density
            val padV = 4.5f * density
            val dot = 10f * density
            val l = x - padH - dot
            val tt = y - padV
            val rr = x + t.size.width + padH
            val bb = y + t.size.height + padV
            if (!rects.free(l, tt, rr, bb)) continue
            val corner = CornerRadius((bb - tt) / 2f)
            drawRoundRect(p.shadow, Offset(l, tt + 1.5f * density), Size(rr - l, bb - tt), corner, alpha = 0.10f)
            drawRoundRect(p.chip, Offset(l, tt), Size(rr - l, bb - tt), corner, alpha = 0.96f)
            drawCircle(r.zoneColorOf(zone.id), 3.6f * density, Offset(l + padH + 2.5f * density, y + t.size.height / 2f))
            drawText(t, p.label, Offset(x + 1f * density, y))
            rects.claim(l, tt, rr, bb)
        }
    }

    // object labels, front-most first so nearer labels win collisions
    for (idx in scene.items.indices.reversed()) {
        val item = scene.items[idx]
        val k = item.objectIndex
        if (k < 0 || k == sel) continue
        if (r.filterActive && !r.matches[k]) continue
        val o = model.objects[k]
        val ax = cam.toScreenX(item.anchorX)
        val ay = cam.toScreenY(item.anchorY)
        if (ax < -60 || ay < -60 || ax > w + 60 || ay > h + 60) continue
        val screenW = (item.bounds.right - item.bounds.left) * cam.scale
        val isStage = o.kind == ObjectKind.HALL || o.kind == ObjectKind.STAGE

        if (r.live[k] && isStage) {
            if (lod == Lod.OVERVIEW) {
                drawCircle(Color.White, 6f * density, Offset(ax, ay))
                drawCircle(LIVE_RED, 4.5f * density, Offset(ax, ay))
            } else {
                val t = labels.live
                val pw = t.size.width + 14f * density
                val ph = t.size.height + 5f * density
                val lx = ax - pw / 2f
                val ly = ay - ph - 14f * density
                drawRoundRect(LIVE_RED, Offset(lx, ly), Size(pw, ph), CornerRadius(ph / 2f))
                drawCircle(Color.White, 2.2f * density, Offset(lx + 6f * density, ly + ph / 2f))
                drawText(t, Color.White, Offset(lx + 9.5f * density, ly + 2.5f * density))
                rects.claim(lx, ly, lx + pw, ly + ph)
            }
        }

        when {
            o.kind == ObjectKind.SERVICE -> {
                val gate = o.serviceType == ServiceType.ENTRANCE
                if (lod == Lod.OVERVIEW && !gate) continue
                val rad = (if (lod == Lod.DETAIL) 11.5f else 9.5f) * density
                if (!rects.free(ax - rad, ay - rad, ax + rad, ay + rad)) continue
                drawCircle(p.shadow, rad + 2f * density, Offset(ax, ay + 1.2f * density), alpha = 0.14f)
                drawCircle(Color.White, rad + 1.6f * density, Offset(ax, ay))
                drawCircle(r.accent[k], rad, Offset(ax, ay))
                val s = rad * 1.15f
                translate(ax - s / 2f, ay - s / 2f) { with(icons.service(o.serviceType)) { draw(Size(s, s), colorFilter = white) } }
                rects.claim(ax - rad, ay - rad, ax + rad, ay + rad)
                if (lod == Lod.DETAIL || gate) {
                    val t = labels.name[k]
                    val lx = ax - t.size.width / 2f
                    val ly = ay + rad + 3f * density
                    if (rects.free(lx, ly, lx + t.size.width, ly + t.size.height)) {
                        drawText(t, p.label, Offset(lx, ly))
                        rects.claim(lx, ly, lx + t.size.width, ly + t.size.height)
                    }
                }
            }
            isStage -> {
                if (lod == Lod.OVERVIEW && o.id != "CORE-HALL") continue
                val t = labels.name[k]
                val lx = ax - t.size.width / 2f
                val ly = ay - t.size.height / 2f
                if (!rects.free(lx, ly, lx + t.size.width, ly + t.size.height)) continue
                drawText(t, p.label, Offset(lx, ly))
                rects.claim(lx, ly, lx + t.size.width, ly + t.size.height)
            }
            else -> {
                if (lod == Lod.OVERVIEW) continue
                if (screenW < 16f * density) continue
                drawStandLabel(frame, k, ax, ay, screenW, cam, p, density, st, rects, lod)
            }
        }
    }
}

/**
 * A stand's label. With its logo on the roof, the label sits just below the logo on the front of the stand: the booth
 * code in a pill of the brand colour, then at detail zoom the exhibitor's name and what they do (their category), with
 * a halo so they read over roofs and floors. Without a decal it falls back to the code (and name) on the roof centre.
 * Status and favourite dots sit at the stand's upper-right.
 */
@Suppress("LongParameterList")
private fun DrawScope.drawStandLabel(
    frame: LevelFrame,
    k: Int,
    ax: Float,
    ay: Float,
    screenW: Float,
    cam: Camera,
    p: MapPalette,
    density: Float,
    st: MapStrokes,
    rects: LabelRects,
    lod: Lod,
) {
    val r = frame.render
    val labels = frame.labels
    val dressing = frame.dressing
    val code = labels.code[k]
    val decal = dressing.showsDecal(k, MIN_DECAL_DP * density / cam.scale) && frame.logos[k] != null
    val showName = lod == Lod.DETAIL && screenW > 44f * density
    val cx = if (decal) cam.toScreenX(dressing.labelX[k]) else ax
    // code pill
    val padH = 4f * density
    val pillW = code.size.width + padH * 2
    val pillH = code.size.height + 2f * density
    var top = if (decal) cam.toScreenY(dressing.labelY[k]) - pillH * 0.35f else ay - (if (showName) pillH else pillH / 2f)
    val name = if (showName) labels.name[k] else null
    val category = if (showName) labels.category[k] else null
    val blockW = max(pillW, max(name?.size?.width?.toFloat() ?: 0f, category?.size?.width?.toFloat() ?: 0f))
    val blockH = pillH + (name?.let { it.size.height + 1f * density } ?: 0f) + (category?.size?.height?.toFloat() ?: 0f)
    val l = cx - blockW / 2f
    val blockTop = top
    if (!rects.free(l, blockTop, l + blockW, blockTop + blockH)) return
    val branded = dressing.dressed[k]
    val pillColor = if (branded) dressing.brand[k] else p.chip
    val pl = cx - pillW / 2f
    drawRoundRect(p.shadow, Offset(pl, top + 1f * density), Size(pillW, pillH), CornerRadius(pillH / 2f), alpha = 0.18f)
    drawRoundRect(pillColor, Offset(pl, top), Size(pillW, pillH), CornerRadius(pillH / 2f))
    drawText(code, if (branded) Color.White else p.label, Offset(cx - code.size.width / 2f, top + 1f * density))
    top += pillH + 1f * density
    val halo = st.halo(p.chip)
    if (name != null) {
        drawText(name, p.label, Offset(cx - name.size.width / 2f, top), shadow = halo)
        top += name.size.height
    }
    if (category != null) {
        drawText(category, if (branded) lerp(dressing.brand[k], p.label, 0.35f) else p.labelSoft,
            Offset(cx - category.size.width / 2f, top), shadow = halo)
    }
    rects.claim(l, blockTop, l + blockW, blockTop + blockH)
    // status and favourite marks in the upper-right corner of the stand
    val mx = min(ax + screenW * 0.32f, ax + 24f * density)
    val my = ay - 9f * density
    if (r.status[k] == ObjectStatus.FULL) drawCircle(FULL_RED, 3.6f * density, Offset(mx, my))
    if (r.status[k] == ObjectStatus.LIMITED) drawCircle(LIMITED, 3.6f * density, Offset(mx, my))
    if (r.favorite[k]) drawCircle(FAVOURITE, 3.4f * density, Offset(mx - 9f * density, my))
}

/** Primary teardrop pin above the selected object with a name chip beside it; it drops in with a spring. */
@Suppress("LongParameterList")
private fun DrawScope.drawSelectionPin(
    frame: LevelFrame,
    k: Int,
    ax: Float,
    ay: Float,
    p: MapPalette,
    density: Float,
    icons: MapIcons,
    shapes: MapShapes,
    rects: LabelRects,
    drop: Float,
) {
    val o = frame.model.objects[k]
    val lift = (1f - drop) * 26f * density
    val tipY = ay - 2f * density - lift
    val a = drop.coerceIn(0f, 1f)
    // contact shadow on the ground, sharper as the pin lands
    drawOval(p.shadow, Offset(ax - 7f * density, ay - 2.5f * density), Size(14f * density, 5f * density), alpha = 0.22f * a)
    withTransform({ translate(ax, tipY) }) {
        drawPath(shapes.pin, p.shadow, alpha = 0.18f * a)
        translate(0f, -1.5f * density) {
            drawPath(shapes.pin, p.primary, alpha = a)
            drawPath(shapes.pin, Color.White, alpha = a, style = Stroke(2f * density))
            val headY = shapes.pinHeadY
            drawCircle(Color.White, 9.5f * density, Offset(0f, headY), alpha = a)
            val s = 13f * density
            translate(-s / 2f, headY - s / 2f) {
                with(icons.of(o.kind, o.serviceType)) { draw(Size(s, s), alpha = a, colorFilter = ColorFilter.tint(p.primary)) }
            }
        }
    }
    val headCy = tipY + shapes.pinHeadY
    val title = frame.labels.title(k)
    val padH = 10f * density
    val chipH = title.size.height + 9f * density
    val chipW = title.size.width + padH * 2
    val right = ax + 22f * density + chipW < size.width - 8f * density
    val cl = if (right) ax + 22f * density else ax - 22f * density - chipW
    val ct = headCy - chipH / 2f
    val corner = CornerRadius(chipH / 2f)
    drawRoundRect(p.shadow, Offset(cl, ct + 2f * density), Size(chipW, chipH), corner, alpha = 0.14f * a)
    drawRoundRect(p.chip, Offset(cl, ct), Size(chipW, chipH), corner, alpha = a)
    drawText(title, p.label, Offset(cl + padH, ct + 4.5f * density), alpha = a)
    val top = headCy - 16f * density
    rects.claim(min(ax - 16f * density, cl), min(top, ct), max(ax + 16f * density, cl + chipW), ay)
}

// ───────────────────────────── animated marks ─────────────────────────────

/** Pulses around live stages (overview) and the "locating" ripple after a fly-to lands. */
internal fun DrawScope.drawFx(frame: LevelFrame, cam: Camera, p: MapPalette, density: Float, pulse: Float, locate: Float, locateIndex: Int, st: MapStrokes) {
    val r = frame.render
    if (Lod.of(cam.scale, density) == Lod.OVERVIEW && r.anyLive) {
        for (k in r.live.indices) {
            if (!r.live[k]) continue
            val kind = r.model.objects[k].kind
            if (kind != ObjectKind.HALL && kind != ObjectKind.STAGE) continue
            val item = frame.scene.objectItems[k] ?: continue
            val center = Offset(cam.toScreenX(item.anchorX), cam.toScreenY(item.anchorY))
            drawCircle(LIVE_RED, 4.5f * density * (1.4f + 2.2f * pulse), center, alpha = 0.32f * (1f - pulse))
        }
    }
    if (locateIndex >= 0 && locate in 0f..0.999f) {
        val item = frame.scene.objectItems[locateIndex] ?: return
        val center = Offset(cam.toScreenX(item.floorX), cam.toScreenY(item.floorY))
        drawCircle(p.primary, (10f + 30f * locate) * density, center, alpha = 0.14f * (1f - locate))
        for (i in 0 until 3) {
            val t = ((locate * 1.5f) - i * 0.22f).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) continue
            drawCircle(p.primary, (8f + 52f * t) * density, center, alpha = 0.7f * (1f - t), style = st.ring)
        }
    }
}
