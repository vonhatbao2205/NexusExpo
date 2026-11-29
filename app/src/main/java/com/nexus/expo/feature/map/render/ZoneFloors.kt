package com.nexus.expo.feature.map.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.Shader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.core.graphics.ColorUtils
import com.nexus.expo.mapengine.HitTester
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.model.venue.DecorKind
import com.nexus.expo.model.venue.ZoneTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
internal fun rememberFloorTiles(density: Float, night: Float): FloorTiles {
    val step = (night * 6f).roundToInt() / 6f
    return remember(density, step) { FloorTiles(density, step) }
}

/** Both levels use this cache during a cross-fade. Unvisited floors need no bitmaps. */
internal class FloorTiles(private val density: Float, val night: Float) {
    private val tiles = arrayOfNulls<FloorTile>(ZoneTheme.entries.size)

    operator fun get(theme: ZoneTheme): FloorTile =
        tiles[theme.ordinal] ?: floorTile(theme, density, night).also { tiles[theme.ordinal] = it }
}

@Composable
internal fun rememberZoneFloors(scene: ProjectedScene, tiles: FloorTiles): ZoneFloors {
    val model = scene.model
    val themes = remember(model) {
        val carpet = model.ground.firstOrNull { it.kind == DecorKind.FLOOR &&
            it.decor.zoneId?.let(model.venue.zoneById::get)?.theme == ZoneTheme.CONFERENCE }
        model.ground.map { prepared ->
            val d = prepared.decor
            when (d.kind) {
                DecorKind.FLOOR, DecorKind.PLAZA, DecorKind.BRIDGE -> d.zoneId?.let { model.venue.zoneById[it]?.theme }
                // The venue names this annulus but leaves it unzoned, like the radial pedestrian avenues.
                DecorKind.CORRIDOR -> when {
                    d.label == "Ring Promenade" -> ZoneTheme.CORE
                    carpet != null && d.points.all { HitTester.contains(carpet.world, it.x, it.y) } -> ZoneTheme.CONFERENCE
                    else -> null
                }
                else -> null
            }
        }
    }
    val projection = scene.projection
    return remember(model, tiles, projection.tiltDeg, projection.rotationDeg) {
        ZoneFloors(scene, themes, tiles)
    }
}

internal class FloorTile(val bitmap: Bitmap, val metres: Float)

/** Each tile is in floor metres. Compose applies the camera after the shader's tile-to-world and
 * world-to-scene transforms, so tilt, pinches and pans move the finish with its floor. */
internal class ZoneFloors(
    scene: ProjectedScene, themes: List<ZoneTheme?>, tiles: FloorTiles,
) {
    private class Finish(
        val surface: Brush, val contours: Path?, val inlay: Path?, val color: Color, val style: DrawStyle, val wash: Color,
    )
    private val ground: Array<Finish?>

    init {
        val model = scene.model
        val projection = scene.projection
        val ink = tiles.night
        val toScene = Matrix().apply {
            setValues(floatArrayOf(projection.cosPhi, -projection.sinPhi, projection.sceneX(0f, 0f),
                projection.sinPhi * projection.cosTilt, projection.cosPhi * projection.cosTilt, projection.sceneY(0f, 0f),
                0f, 0f, 1f))
        }
        val core = model.venue.zones.firstOrNull { it.theme == ZoneTheme.CORE }?.boundary.orEmpty()
        val cx = if (core.isEmpty()) model.pivotX else (core.minOf { it.x } + core.maxOf { it.x }) / 2f
        val cy = if (core.isEmpty()) model.pivotY else (core.minOf { it.y } + core.maxOf { it.y }) / 2f
        ground = Array(model.ground.size) { i ->
            val theme = themes[i] ?: return@Array null
            val d = model.ground[i]
            val zone = d.decor.zoneId?.let { model.venue.zoneById[it] }
            val anchor = zone?.labelAnchor
            val angle = if (anchor == null) 0f else Math.toDegrees(atan2(anchor.y - cy, anchor.x - cx).toDouble()).toFloat()
            val tile = tiles[theme]
            val metresPerPixel = tile.metres / tile.bitmap.width
            val matrix = Matrix().apply {
                setScale(metresPerPixel, metresPerPixel)
                postRotate(angle)
                postTranslate(anchor?.x ?: cx, anchor?.y ?: cy)
                postConcat(toScene)
            }
            val surface = ShaderBrush(BitmapShader(tile.bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
                setLocalMatrix(matrix)
            })
            val inlay = when {
                theme == ZoneTheme.ROBOTICS && d.kind == DecorKind.FLOOR -> hazardStripes(d.world)
                theme == ZoneTheme.CORE -> plankSeams(d.world, cx, cy)
                else -> null
            }
            inlay?.transform(toScene)
            val color = if (theme == ZoneTheme.CORE) lerp(Color(0xFFA88865), Color(0xFF6C5744), ink)
                else lerp(Color(0xFFC79C65), Color(0xFFB9894C), ink)
            val wash = when {
                d.kind == DecorKind.PLAZA -> Color.White.copy(alpha = 0.10f - 0.05f * ink)
                d.kind == DecorKind.CORRIDOR && theme == ZoneTheme.CONFERENCE ->
                    lerp(Color.White, Color(0xFF818CA2), ink).copy(alpha = 0.36f)
                else -> Color.Transparent
            }
            Finish(surface, ringContours(scene.ground[i].second), inlay?.asComposePath(), color,
                if (theme == ZoneTheme.CORE) Stroke(0.12f) else Fill, wash)
        }
    }

    fun outline(i: Int, polygon: Path): Path = ground[i]?.contours ?: polygon

    fun fill(scope: DrawScope, i: Int, path: Path, fallback: Color) = with(scope) {
        val finish = ground[i]
        if (finish == null) drawPath(path, fallback) else {
            drawPath(path, finish.surface)
            if (finish.wash.alpha > 0) drawPath(path, finish.wash)
            if (finish.inlay != null) clipPath(path) { drawPath(finish.inlay, finish.color, style = finish.style) }
        }
    }
}

/** The venue joins the outer and inner loops of an annulus with a return edge. Split the loops
 * before stroking the floor so the border doesn't draw a line across the decking or carpet. */
private fun ringContours(p: FloatArray): Path? {
    val last = p.size - 2
    val join = (6 until last - 6 step 2).firstOrNull { k ->
        p[k] == p[0] && p[k + 1] == p[1] && p[k + 2] == p[last] && p[k + 3] == p[last + 1]
    } ?: return null
    return Path().apply {
        for (k in p.indices step 2) {
            when (k) {
                0, join + 2 -> moveTo(p[k], p[k + 1])
                join, last -> close()
                else -> lineTo(p[k], p[k + 1])
            }
        }
    }
}

/** One marking follows each long wall, with enough clearance at the chamfered corners. */
private fun hazardStripes(points: FloatArray): AndroidPath {
    val path = AndroidPath()
    var area = 0f
    for (k in points.indices step 2) {
        val j = (k + 2) % points.size
        area += points[k] * points[j + 1] - points[j] * points[k + 1]
    }
    for (k in points.indices step 2) {
        val j = (k + 2) % points.size
        val dx = points[j] - points[k]
        val dy = points[j + 1] - points[k + 1]
        val length = hypot(dx, dy)
        if (length < 8f) continue
        val tx = dx / length
        val ty = dy / length
        val inward = if (area >= 0f) 1f else -1f
        val nx = -ty * inward
        val ny = tx * inward
        var run = 1.3f
        while (run < length - 3f) {
            val x = points[k] + tx * run + nx * 0.45f
            val y = points[k + 1] + ty * run + ny * 0.45f
            path.moveTo(x, y)
            path.lineTo(x + tx, y + ty)
            path.lineTo(x + tx * 1.7f + nx, y + ty * 1.7f + ny)
            path.lineTo(x + tx * 0.7f + nx, y + ty * 0.7f + ny)
            path.close()
            run += 2.3f
        }
    }
    return path
}

/** Stagger plank ends between concentric courses, following the actual radii of the promenade. */
private fun plankSeams(points: FloatArray, cx: Float, cy: Float): AndroidPath {
    val radii = (points.indices step 2).map { hypot(points[it] - cx, points[it + 1] - cy) }
    val inner = radii.min()
    val outer = radii.max()
    val rows = ((outer - inner) / 1.15f).roundToInt().coerceAtLeast(1)
    val width = (outer - inner) / rows
    return AndroidPath().apply {
        for (row in 0 until rows) {
            val r = inner + row * width
            if (row > 0) addCircle(cx, cy, r, AndroidPath.Direction.CW)
            val joints = (2 * PI * r / 8.5).roundToInt().coerceAtLeast(1)
            for (j in 0 until joints) {
                val angle = 2.0 * PI * (j + row * 0.38) / joints
                val x = cos(angle).toFloat()
                val y = sin(angle).toFloat()
                moveTo(cx + r * x, cy + r * y)
                lineTo(cx + (r + width) * x, cy + (r + width) * y)
            }
        }
    }
}

/** Artwork uses a 120-unit square. Each finish has its own repeat length in metres. */
private const val TILE = 120f

private fun floorTile(theme: ZoneTheme, density: Float, night: Float): FloorTile {
    val metres = when (theme) {
        ZoneTheme.SPACE -> 28f
        ZoneTheme.DIGITAL_ARTS -> 32f
        ZoneTheme.MOBILITY -> 18f
        ZoneTheme.GREEN -> 6f
        ZoneTheme.CONFERENCE -> 4f
        ZoneTheme.CORE, ZoneTheme.ROBOTICS, ZoneTheme.GAMING, ZoneTheme.LAUNCHPAD -> 12f
    }
    val px = (metres * (10f * density).coerceIn(12f, 24f)).roundToInt()
    val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val tile = TilePainter(Canvas(bitmap).apply { scale(px / TILE, px / TILE) }, night)
    with(tile) {
        when (theme) {
            ZoneTheme.SPACE -> space()
            ZoneTheme.ROBOTICS -> robotics()
            ZoneTheme.GAMING -> gaming()
            ZoneTheme.DIGITAL_ARTS -> arts()
            ZoneTheme.MOBILITY -> mobility()
            ZoneTheme.GREEN -> green()
            ZoneTheme.CORE -> timber()
            ZoneTheme.CONFERENCE -> carpet()
            ZoneTheme.LAUNCHPAD -> launchpad()
        }
    }
    bitmap.setHasMipMap(true)
    return FloorTile(bitmap, metres)
}

private class TilePainter(val canvas: Canvas, val night: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val random = Random(913)

    // Native ARGB colours here are the inks of the material, independent of exhibitor brand colours.
    private fun color(day: Int, dark: Int): Int =
        ColorUtils.blendARGB(ColorUtils.setAlphaComponent(day, 255), ColorUtils.setAlphaComponent(dark, 255), night)

    private fun line(x: Float, y: Float, x2: Float, y2: Float, rgb: Int, width: Float) {
        paint.color = rgb
        paint.strokeWidth = width
        canvas.drawLine(x, y, x2, y2, paint)
    }

    private fun scatter(count: Int, rgb: Int, radius: Float) {
        paint.color = rgb
        repeat(count) {
            val r = radius * (0.35f + random.nextFloat() * 0.65f)
            val x = r + random.nextFloat() * (TILE - 2 * r)
            val y = r + random.nextFloat() * (TILE - 2 * r)
            canvas.drawCircle(x, y, r, paint)
        }
    }

    fun space() {
        canvas.drawColor(color(0x425D89, 0x15233F))
        scatter(180, color(0x5F769A, 0x253856), 0.65f)
        scatter(70, color(0x344F78, 0x101D34), 0.9f)
        scatter(28, color(0x8092B0, 0x496185), 0.8f)
        paint.style = Paint.Style.STROKE
        paint.color = color(0x637DA5, 0x34496E)
        paint.strokeWidth = 0.55f
        canvas.save()
        canvas.rotate(-22f, 67f, 58f)
        canvas.drawArc(16f, 33f, 112f, 82f, 205f, 122f, false, paint)
        canvas.drawArc(13f, 30f, 115f, 85f, 237f, 72f, false, paint)
        canvas.restore()
        paint.style = Paint.Style.FILL
        val star = color(0xACBACE, 0x7087AC)
        line(26f, 78f, 29.8f, 78f, star, 0.6f)
        line(27.9f, 76.1f, 27.9f, 79.9f, star, 0.6f)
    }

    fun robotics() {
        canvas.drawColor(color(0xCEDDE0, 0x233746))
        for (i in 0..6) {
            val x = i * 20f
            val major = i % 3 == 0
            val rgb = if (major) color(0xA7C0C8, 0x3B5567) else color(0xBBD0D6, 0x2E4556)
            val width = if (major) 1.65f else 0.95f
            line(x, 0f, x, TILE, rgb, width)
            line(0f, x, TILE, x, rgb, width)
        }
        val mark = color(0x89A8AF, 0x5B7582)
        line(55.8f, 60f, 64.2f, 60f, mark, 1.45f)
        line(60f, 55.8f, 60f, 64.2f, mark, 1.45f)
    }

    fun gaming() {
        canvas.drawColor(color(0x332B47, 0x1B1730))
        for (i in 0..2) {
            val axis = i * 60f
            val cool = color(0x564C71, 0x6DBCD0)
            val warm = color(0x63465E, 0xBE78B7)
            for (pass in 0..2) {
                val alpha = when (pass) { 0 -> 22; 1 -> 42; else -> (155 + night * 73).toInt() }
                val width = when (pass) { 0 -> 5f + night * 3f; 1 -> 3f; else -> 1.15f }
                line(axis, 0f, axis, TILE, ColorUtils.setAlphaComponent(cool, alpha), width)
                line(0f, axis, TILE, axis, ColorUtils.setAlphaComponent(warm, alpha), width)
            }
        }
    }

    fun arts() {
        paint.shader = LinearGradient(0f, 0f, 60f, 60f, intArrayOf(
            color(0xB7B1D9, 0x35304C), color(0xD9C9DE, 0x4B374C),
            color(0xCBC0DD, 0x403653), color(0xB7B1D9, 0x35304C)), null, Shader.TileMode.REPEAT)
        canvas.drawRect(0f, 0f, TILE, TILE, paint)
        paint.shader = null
        // Match the tangent across both tile edges for an unbroken brush sweep.
        paint.style = Paint.Style.STROKE
        for (row in -1..2) {
            val y = row * 60f + 14f
            val sweep = AndroidPath().apply {
                moveTo(0f, y)
                cubicTo(36f, y - 25f, 84f, y + 25f, TILE, y)
            }
            paint.color = 0x17FBECFA
            paint.strokeWidth = 9f
            canvas.drawPath(sweep, paint)
            paint.color = 0x187F68AC
            paint.strokeWidth = 0.9f
            sweep.offset(0f, 6.5f)
            canvas.drawPath(sweep, paint)
        }
        paint.style = Paint.Style.FILL
    }

    fun mobility() {
        canvas.drawColor(color(0x97AAAA, 0x263538))
        scatter(630, color(0x788F91, 0x19292F), 0.55f)
        scatter(430, color(0xB6C2BC, 0x3D4D4E), 0.6f)
        val ink = color(0xB9C5C0, 0x485C5B)
        for (x in 48..57 step 9) {
            line(x.toFloat(), 52f, x + 6f, 60f, ink, 1.65f)
            line(x + 6f, 60f, x.toFloat(), 68f, ink, 1.65f)
        }
    }

    fun green() {
        canvas.drawColor(color(0xA9B295, 0x32473A))
        for (row in 0..3) for (col in -1..1) {
            val x = 60f * col + 30f * (row % 2)
            val y = row * 30f
            paint.color = if ((row + col) % 2 == 0) color(0xDAC4AC, 0x4E4135) else color(0xD2BBA3, 0x453B32)
            canvas.drawRoundRect(x + 1.2f, y + 1.2f, x + 58.8f, y + 28.8f, 1.6f, 1.6f, paint)
        }
        scatter(90, color(0xC1AB90, 0x514A3B), 0.7f)
    }

    fun timber() {
        canvas.drawColor(color(0xDBC5A6, 0x443A30))
        scatter(180, color(0xCBB496, 0x554738), 0.48f)
    }

    fun carpet() {
        canvas.drawColor(color(0xBAC2D0, 0x323442))
        for (i in 0..20) {
            val x = i * 6f
            line(x, 0f, x, TILE, color(0x9DA9BC, 0x292D3B), if (i % 5 == 0) 2.5f else 1.5f)
            line(0f, x, TILE, x, color(0xC6CAD7, 0x414153), 1.3f)
        }
    }

    fun launchpad() {
        canvas.drawColor(color(0xDFD4B8, 0x393426))
        val seam = color(0xC0AD84, 0x5D513A)
        // Each Y junction is drawn once. Rows displaced by half a cell share all three edges.
        for (row in -1..4) for (col in -1..2) {
            val x = col * 60f + (row and 1) * 30f
            val y = row * 30f
            line(x, y, x, y + 20f, seam, 1.4f)
            line(x, y, x - 30f, y - 10f, seam, 1.4f)
            line(x, y, x + 30f, y - 10f, seam, 1.4f)
        }
    }
}
