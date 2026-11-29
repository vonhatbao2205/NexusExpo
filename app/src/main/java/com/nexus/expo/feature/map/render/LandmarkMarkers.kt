package com.nexus.expo.feature.map.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.MutableRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.expo.designsystem.theme.BeVietnamPro
import com.nexus.expo.designsystem.theme.SpaceGrotesk
import com.nexus.expo.feature.map.ObjectFacts
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.Lod
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.model.venue.ObjectKind
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

internal enum class MarkerPosition(val angle: Float) { ABOVE(0f), RIGHT(90f), LEFT(-90f), BELOW(180f) }

/** The glyph, picture and chip share one tap target even where they sit above the physical roof. */
internal class Landmark private constructor(
    val index: Int,
    val kind: ObjectKind,
    val name: TextLayoutResult,
    val session: TextLayoutResult?,
    val overview: Boolean,
) {
    var visible = false
    val photo = MutableRect(0f, 0f, 0f, 0f)
    val chip = MutableRect(0f, 0f, 0f, 0f)
    var stem = Offset.Zero
    var stemAngle = 0f

    fun contains(x: Float, y: Float): Boolean = visible &&
        (photo.contains(Offset(x, y)) || chip.contains(Offset(x, y)))

    /** Use the same bounds for drawing, collision checks and taps, even at the edge of the screen. */
    fun place(
        x: Float, y: Float, side: Float, chipW: Float, chipH: Float,
        position: MarkerPosition, rects: LabelRects, d: Float, viewWidth: Float,
    ): Boolean {
        val gap = 5f * d
        val cx = when (position) {
            MarkerPosition.RIGHT -> x + side / 2f + gap
            MarkerPosition.LEFT -> x - side / 2f - gap
            else -> x
        }
        val overlap = if (chipH > 0f) 3f * d else 0f
        val bottom = when (position) {
            MarkerPosition.ABOVE -> y - gap - chipH + overlap
            MarkerPosition.BELOW -> y + gap + side
            else -> y + side / 2f
        }
        photo.set(cx - side / 2f, bottom - side, cx + side / 2f, bottom)
        var chipLeft = cx - chipW / 2f
        if (chipW > 0f && viewWidth >= chipW + 2f * gap) {
            // Keep the name in frame, then slide it out with the last visible half of the photo.
            val edgeX = cx.coerceIn(0f, viewWidth)
            val exit = (cx - edgeX) * (chipW + gap) / (side / 2f)
            chipLeft = (edgeX - chipW / 2f).coerceIn(gap, viewWidth - chipW - gap) + exit
        }
        chip.set(chipLeft, bottom - overlap, chipLeft + chipW, bottom - overlap + chipH)
        if (!rects.free(photo.left - d, photo.top - d, photo.right + d, photo.bottom + d) ||
            (chipH > 0f && !rects.free(chip.left - d, chip.top, chip.right + d, chip.bottom + d))) return false
        rects.claim(photo.left - d, photo.top - d, photo.right + d, photo.bottom + d)
        if (chipH > 0f) rects.claim(chip.left - d, chip.top, chip.right + d, chip.bottom + d)
        stem = when (position) {
            MarkerPosition.ABOVE -> Offset(x, chip.bottom - d)
            MarkerPosition.RIGHT -> Offset(photo.left + d, y)
            MarkerPosition.LEFT -> Offset(photo.right - d, y)
            MarkerPosition.BELOW -> Offset(x, photo.top + d)
        }
        stemAngle = position.angle
        visible = true
        return true
    }

    companion object {
        fun forLevel(model: SceneModel, facts: Map<String, ObjectFacts>, measure: TextMeasurer, density: Density): List<Landmark> {
            val nameStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            val sessionStyle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium, fontSize = 10.sp)
            val width = Constraints(maxWidth = with(density) { 128.dp.roundToPx() })
            fun line(text: String, style: TextStyle) =
                measure.measure(text, style, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = width)
            return model.objects.mapIndexedNotNull { i, o ->
                if (!o.kind.hasPicture) return@mapIndexedNotNull null
                Landmark(i, o.kind, line(o.name, nameStyle), facts[o.id]?.live?.let { line(it.title, sessionStyle) },
                    o.kind == ObjectKind.STAGE || o.id == "CORE-HALL")
            }.sortedBy { when {
                it.session != null -> 0
                it.overview || it.kind == ObjectKind.HALL -> 1
                it.kind == ObjectKind.PAVILION -> 2
                else -> 3
            } }
        }
    }
}

internal val ObjectKind.hasPicture: Boolean
    get() = this == ObjectKind.STAGE || this == ObjectKind.HALL || this == ObjectKind.PAVILION || this == ObjectKind.MEETING_ROOM

/** Clip geometry stays in local tile coordinates so a pan only translates an existing path. */
internal class PictureSize(val side: Float, density: Float) {
    val radius = CornerRadius(side * .24f)
    val rim = 2f * density
    val clip = Path().apply {
        addRoundRect(RoundRect(rim, rim, side - rim, side - rim, CornerRadius(radius.x - rim)))
    }
    val pixels = IntSize(side.roundToInt(), side.roundToInt())
    val size = Size(side, side)
    // Rasterize the penumbra once per size. Only the bitmap translates during pan and zoom.
    private val shadowPad = ceil(6f * density).toInt()
    val shadowOffset = Offset(-shadowPad.toFloat(), 1.8f * density - shadowPad)
    val shadow = Bitmap.createBitmap(pixels.width + 2 * shadowPad, pixels.height + 2 * shadowPad, Bitmap.Config.ARGB_8888).also { bitmap ->
        bitmap.density = Bitmap.DENSITY_NONE
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x49202A40
            maskFilter = BlurMaskFilter(2.8f * density, BlurMaskFilter.Blur.NORMAL)
        }
        val pad = shadowPad.toFloat()
        Canvas(bitmap).drawRoundRect(pad, pad, pad + side, pad + side, radius.x, radius.y, paint)
    }.asImageBitmap()
    val pointer = Path().apply {
        moveTo(-4f * density, 0f)
        lineTo(4f * density, 0f)
        lineTo(0f, 6f * density)
        close()
    }
}

private val LiveRed = Color(0xFFC4213A)

internal fun DrawScope.drawLandmarks(
    frame: LevelFrame, cam: Camera, lod: Lod, p: MapPalette, icons: MapIcons, white: ColorFilter,
    picture: PictureSize, rects: LabelRects, districtStart: Int, d: Float,
) {
    val overview = lod == Lod.OVERVIEW
    val side = picture.side
    val districtEnd = rects.count
    for (i in frame.markers.indices) {
        val m = frame.markers[i]
        m.visible = false
        val k = m.index
        if (k == frame.render.selectedIndex || !frame.render.matches[k] || (overview && !m.overview)) continue
        val item = frame.scene.objectItems[k] ?: continue
        val x = cam.toScreenX(item.anchorX)
        val anchor = cam.toScreenY(item.anchorY)
        // If the landmark is on the itinerary its numbered disc becomes the foot of the marker.
        val planned = frame.render.planOrder[k] > 0
        val tip = anchor - (if (planned) 28f else 1f) * d
        val session = if (lod == Lod.DETAIL) m.session else null
        val chipW = if (overview) 0f else max(m.name.size.width, session?.size?.width ?: 0) + 14f * d
        val chipH = if (overview) 0f else m.name.size.height + (session?.size?.height ?: 0) + 5f * d
        val margin = max(side, chipW) + 16f * d
        if (x < -margin || x > size.width + margin || tip < -side || tip > size.height + side + chipH) continue
        if (!m.place(x, tip, side, chipW, chipH, MarkerPosition.ABOVE, rects, d, size.width)) {
            if (!m.overview && m.kind != ObjectKind.HALL) continue
            val shift = if (planned) 15f * d else 0f
            val sideY = if (planned) anchor - 13f * d else anchor
            if (!m.place(x + shift, sideY, side, chipW, chipH, MarkerPosition.RIGHT, rects, d, size.width) &&
                !m.place(x - shift, sideY, side, chipW, chipH, MarkerPosition.LEFT, rects, d, size.width) &&
                !m.place(x, anchor, side, chipW, chipH, MarkerPosition.BELOW, rects, d, size.width)) {
                if (!overview || planned) continue
                // When a district label covers the roof, let the pointer meet its near edge.
                val edge = rects.coveringTop(x, anchor, districtStart, districtEnd)
                if (edge.isNaN() || !m.place(x, edge, side, 0f, 0f, MarkerPosition.ABOVE, rects, d, size.width)) continue
            }
        }
        translate(m.stem.x, m.stem.y) {
            rotate(m.stemAngle, Offset.Zero) {
                drawPath(picture.pointer, if (overview || m.stemAngle != 0f) Color.White else p.chip)
            }
        }
        translate(m.photo.left, m.photo.top) {
            drawImage(picture.shadow, picture.shadowOffset)
            drawRoundRect(Color.White, size = picture.size, cornerRadius = picture.radius)
            val bitmap: ImageBitmap? = frame.landmarks[frame.model.objects[k].id]
            if (bitmap != null) {
                clipPath(picture.clip) { drawImage(bitmap, dstSize = picture.pixels) }
            } else {
                val rim = picture.rim
                drawRoundRect(frame.render.zone[k], Offset(rim, rim), Size(side - 2 * rim, side - 2 * rim),
                    CornerRadius(picture.radius.x - rim))
                val inset = side * .24f
                translate(inset, inset) {
                    with(icons.of(m.kind, null)) { draw(Size(side - 2 * inset, side - 2 * inset), colorFilter = white) }
                }
            }
            if (m.session != null) {
                if (overview) {
                    drawCircle(Color.White, 3.9f * d, Offset(side - 4.5f * d, 4.5f * d))
                    drawCircle(LiveRed, 2.6f * d, Offset(side - 4.5f * d, 4.5f * d))
                } else {
                    val t = frame.labels.live
                    val bw = t.size.width + 9f * d
                    val bh = t.size.height + 1.5f * d
                    drawRoundRect(LiveRed, Offset(side - bw, 0f), Size(bw, bh), CornerRadius(bh / 2f))
                    drawText(t, Color.White, Offset(side - bw + 4.5f * d, .75f * d))
                }
            }
        }
        if (!overview) {
            val corner = CornerRadius(7f * d)
            drawRoundRect(p.shadow, Offset(m.chip.left, m.chip.top + 1.2f * d), Size(chipW, chipH), corner, alpha = .13f)
            drawRoundRect(p.chip, m.chip.topLeft, Size(chipW, chipH), corner)
            val nameY = m.chip.top + 2.5f * d
            drawText(m.name, p.label, Offset(m.chip.center.x - m.name.size.width / 2f, nameY))
            if (session != null) drawText(session, p.labelSoft,
                Offset(m.chip.center.x - session.size.width / 2f, nameY + m.name.size.height))
        }
    }
}
