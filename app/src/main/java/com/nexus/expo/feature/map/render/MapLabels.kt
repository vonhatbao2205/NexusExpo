package com.nexus.expo.feature.map.render

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.nexus.expo.designsystem.theme.BeVietnamPro
import com.nexus.expo.designsystem.theme.SpaceGrotesk
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.Zone

/**
 * Every text drawn on the canvas, measured **once** per level (not per frame). Drawing then only
 * positions an existing [TextLayoutResult] and tints it.
 */
class MapLabels(model: SceneModel, measurer: TextMeasurer, density: Density) {
    private val codeStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = 10.sp)
    private val nameStyle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
    private val stageStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    private val zoneStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, letterSpacing = 0.9.sp)
    private val pinStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 11.sp)
    private val chipStyle = TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.8.sp)

    private val nameWidth = with(density) { 116.sp.roundToPx() }

    val code: Array<TextLayoutResult> = Array(model.objects.size) { measurer.measure(model.objects[it].code, codeStyle) }
    val name: Array<TextLayoutResult> = Array(model.objects.size) { i ->
        val o = model.objects[i]
        val stage = o.kind == ObjectKind.HALL || o.kind == ObjectKind.STAGE
        measurer.measure(
            o.name, if (stage) stageStyle else nameStyle, overflow = TextOverflow.Ellipsis, maxLines = if (stage) 2 else 1,
            constraints = Constraints(maxWidth = nameWidth),
        )
    }
    private val categoryStyle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.Medium, fontSize = 9.5.sp, textAlign = TextAlign.Center)

    /** What an exhibitor does ("Fleet robotics"), shown under the stand's name at detail zoom; null without exhibitor. */
    val category: Array<TextLayoutResult?> = Array(model.objects.size) { i ->
        model.objects[i].exhibitorId?.let { model.venue.exhibitorById[it]?.category }?.let {
            measurer.measure(it, categoryStyle, overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = nameWidth))
        }
    }
    val zones: List<Pair<Zone, TextLayoutResult>> = model.venue.zones.filter { it.levelId == model.levelId }
        .map { it to measurer.measure(it.name.uppercase(), zoneStyle) }
    private val titleStyle = TextStyle(fontFamily = BeVietnamPro, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    private val titleWidth = with(density) { 190.sp.roundToPx() }
    private val pins = HashMap<Int, TextLayoutResult>()
    private val titles = HashMap<Int, TextLayoutResult>()
    private val lazyMeasurer = measurer
    private val objects = model.objects
    val live: TextLayoutResult = measurer.measure("LIVE", chipStyle)

    fun pin(n: Int): TextLayoutResult = pins.getOrPut(n) { lazyMeasurer.measure("$n", pinStyle) }

    /** One-line name for the selection chip, measured the first time the object is selected. */
    fun title(k: Int): TextLayoutResult = titles.getOrPut(k) {
        lazyMeasurer.measure(objects[k].name, titleStyle, overflow = TextOverflow.Ellipsis, maxLines = 1,
            constraints = Constraints(maxWidth = titleWidth))
    }
}
