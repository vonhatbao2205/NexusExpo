package com.nexus.expo.feature.map.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.nexus.expo.model.venue.ObjectKind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import com.nexus.expo.feature.map.render.MapPalette
import com.nexus.expo.model.venue.ServiceType
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.KindFilter
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.feature.map.StatusFilter
import com.nexus.expo.model.venue.Venue
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(ui: MapUiState, vm: MapViewModel, onDismiss: () -> Unit) {
    val f = ui.saved.filter
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = NexusTheme.colors.surfaceRaised) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.filters), style = NexusTheme.type.headline, color = NexusTheme.colors.ink)
            Spacer(Modifier.height(16.dp))
            SectionHeader(stringResource(R.string.filter_district))
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.venue.zones.forEach { z -> FilterChip(z.shortName, z.id in f.zones, { vm.toggleZone(z.id) }, dot = hexColor(z.color)) }
            }
            Spacer(Modifier.height(18.dp))
            SectionHeader(stringResource(R.string.filter_type))
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KindFilter.entries.forEach { k -> FilterChip(stringResource(kindLabel(k)), k in f.kinds, { vm.toggleKind(k) }) }
            }
            Spacer(Modifier.height(18.dp))
            SectionHeader(stringResource(R.string.filter_status))
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusFilter.entries.forEach { s -> FilterChip(stringResource(statusLabel(s)), s in f.statuses, { vm.toggleStatus(s) }) }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NexusButton(stringResource(R.string.clear_filters), vm::clearFilter, tone = ButtonTone.Secondary, modifier = Modifier.weight(1f))
                NexusButton(
                    if (f.isActive) stringResource(R.string.show_results, ui.resultIds.size) else stringResource(R.string.done),
                    onDismiss, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

fun kindLabel(k: KindFilter) = when (k) {
    KindFilter.BOOTHS -> R.string.kind_booths
    KindFilter.STAGES -> R.string.kind_stages
    KindFilter.ROOMS -> R.string.kind_rooms
    KindFilter.SERVICES -> R.string.kind_services
}

fun statusLabel(s: StatusFilter) = when (s) {
    StatusFilter.AVAILABLE -> R.string.status_available
    StatusFilter.LIMITED -> R.string.status_filling_up
    StatusFilter.FULL -> R.string.status_full
    StatusFilter.CLOSED -> R.string.status_closed
    StatusFilter.LIVE_NOW -> R.string.status_live_now
    StatusFilter.IN_PLAN -> R.string.in_plan
    StatusFilter.FAVORITES -> R.string.favorites
}

/** Legend: explains every colour, symbol and state used on the canvas, drawn with the canvas' own colour rules. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LegendSheet(venue: Venue, levelId: Int, onDismiss: () -> Unit) {
    val c = NexusTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.legend), style = NexusTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(14.dp))
            SectionHeader(stringResource(R.string.legend_states))
            val base = hexColor(venue.zones.firstOrNull { it.levelId == levelId && it.id != "CORE" }?.color ?: "#4C6FFF")
            LegendRow(stringResource(R.string.legend_open), stringResource(R.string.legend_open_d)) { Swatch(base, Swatch.Open) }
            LegendRow(stringResource(R.string.legend_limited), stringResource(R.string.legend_limited_d)) { Swatch(base, Swatch.Limited) }
            LegendRow(stringResource(R.string.legend_full), stringResource(R.string.legend_full_d)) { Swatch(base, Swatch.Full) }
            LegendRow(stringResource(R.string.legend_closed), stringResource(R.string.legend_closed_d)) { Swatch(base, Swatch.Closed) }
            LegendRow(stringResource(R.string.legend_selected), stringResource(R.string.legend_selected_pin)) { Swatch(base, Swatch.Selected) }
            LegendRow(stringResource(R.string.legend_dimmed), stringResource(R.string.legend_dimmed_d)) { Swatch(base, Swatch.Dimmed) }
            Spacer(Modifier.height(10.dp))
            SectionHeader(stringResource(R.string.legend_markers))
            LegendRow(stringResource(R.string.legend_plan_pin), stringResource(R.string.legend_plan_pin_d)) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(c.signal), contentAlignment = Alignment.Center) { Text("1", style = NexusTheme.type.code, color = Color.White) }
            }
            LegendRow(stringResource(R.string.status_live), stringResource(R.string.legend_live_d)) { StatusPill("LIVE", StatusTone.Live, solid = true) }
            LegendRow(stringResource(R.string.legend_route), stringResource(R.string.legend_route_dir)) { RouteSample(c.signal) }
            LegendRow(stringResource(R.string.legend_dots), stringResource(R.string.legend_dots_d)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFF5A524)))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE5484D)))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF5C8A)))
                }
            }
            Text(stringResource(R.string.legend_night), style = NexusTheme.type.caption, color = c.inkSoft, modifier = Modifier.padding(vertical = 6.dp))
            Spacer(Modifier.height(10.dp))
            SectionHeader(stringResource(R.string.legend_stands))
            // a real stand of this level, so the sample shows the same brand colour, code and look as the map
            val stand = venue.objects.firstOrNull { it.levelId == levelId && it.kind == ObjectKind.BOOTH && it.exhibitorId != null }
            val brand = stand?.exhibitorId?.let { venue.exhibitorById[it]?.brandColor }?.let(::hexColor) ?: c.signal
            val standZone = stand?.let { venue.zoneById[it.zoneId]?.color }?.let(::hexColor) ?: base
            LegendRow(stringResource(R.string.legend_stand), stringResource(R.string.legend_stand_d)) { StandSwatch(brand, standZone) }
            LegendRow(stringResource(R.string.legend_code), stringResource(R.string.legend_code_d)) {
                Box(Modifier.clip(CircleShape).background(brand).padding(horizontal = 6.dp, vertical = 1.dp)) {
                    Text(stand?.code ?: "A01", style = NexusTheme.type.code, color = Color.White)
                }
            }
            LegendRow(stringResource(R.string.legend_picture), stringResource(R.string.legend_picture_d)) { LandmarkSample(levelId) }
            LegendRow(stringResource(R.string.legend_shapes), stringResource(R.string.legend_shapes_d)) { DomeSwatch(base) }
            Spacer(Modifier.height(10.dp))
            SectionHeader(stringResource(R.string.legend_services))
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    ServiceType.FOOD to R.string.svc_food, ServiceType.RESTROOM to R.string.svc_restroom,
                    ServiceType.FIRST_AID to R.string.svc_first_aid, ServiceType.INFO to R.string.svc_info,
                    ServiceType.LOUNGE to R.string.svc_lounge, ServiceType.CHARGING to R.string.svc_charging,
                    ServiceType.ENTRANCE to R.string.svc_entrance, ServiceType.ELEVATOR to R.string.svc_vertical,
                    ServiceType.CLOAKROOM to R.string.svc_cloakroom,
                ).forEach { (type, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(MapPalette.serviceAccent(type)))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(label), style = NexusTheme.type.caption, color = c.inkSoft)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionHeader(stringResource(R.string.legend_districts))
            Text(stringResource(R.string.legend_districts_d), style = NexusTheme.type.caption, color = c.inkSoft, modifier = Modifier.padding(vertical = 4.dp))
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                venue.zones.forEach { z ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(hexColor(z.color)))
                        Spacer(Modifier.width(6.dp))
                        Text(z.name, style = NexusTheme.type.caption, color = c.inkSoft)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionHeader(stringResource(R.string.legend_gestures))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.legend_gestures_body), style = NexusTheme.type.caption, color = c.inkSoft)
            Spacer(Modifier.height(24.dp))
        }
    }
}

private enum class Swatch { Open, Limited, Full, Closed, Selected, Dimmed }

/** A stand drawn exactly like the canvas does: pastel top over a zone-coloured side face. */
@Composable
private fun Swatch(base: Color, kind: Swatch) {
    val primary = NexusTheme.colors.signal
    Canvas(Modifier.size(36.dp, 26.dp)) {
        val open = lerp(Color.White, base, 0.42f)
        val dim = Color(0xFFB9BFCC)
        val top = when (kind) {
            Swatch.Open, Swatch.Limited, Swatch.Dimmed -> open
            Swatch.Full -> lerp(open, dim, 0.55f)
            Swatch.Closed -> Color(0xFFE6E8EE)
            Swatch.Selected -> lerp(base, Color.White, 0.10f)
        }
        val side = when (kind) {
            Swatch.Closed -> Color(0xFFC9CDD6)
            Swatch.Full -> lerp(lerp(base, Color.White, 0.1f), dim, 0.5f)
            Swatch.Selected -> lerp(base, Color.Black, 0.18f)
            else -> lerp(base, Color.White, 0.10f)
        }
        val alpha = if (kind == Swatch.Dimmed) 0.22f else 1f
        val r = CornerRadius(5f)
        val faceH = size.height - 7f
        drawRoundRect(side, topLeft = Offset(0f, 7f), size = Size(size.width, faceH), cornerRadius = r, alpha = alpha)
        drawRoundRect(top, size = Size(size.width, faceH), cornerRadius = r, alpha = alpha)
        when (kind) {
            Swatch.Limited -> drawRoundRect(Color(0xFFF5A524), size = Size(size.width, faceH), cornerRadius = r, style = Stroke(4f))
            Swatch.Full -> clipRect(0f, 0f, size.width, faceH) {
                var x = -faceH
                while (x < size.width) { drawLine(Color(0xFF1B2240).copy(alpha = 0.22f), Offset(x, faceH), Offset(x + faceH, 0f), 2f); x += 7f }
            }
            Swatch.Closed -> drawRoundRect(Color(0xFF4A5367).copy(alpha = 0.55f), size = Size(size.width, faceH), cornerRadius = r,
                style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
            Swatch.Selected -> {
                drawRoundRect(Color.White, size = Size(size.width, faceH), cornerRadius = r, style = Stroke(7f))
                drawRoundRect(primary, size = Size(size.width, faceH), cornerRadius = r, style = Stroke(3.5f))
            }
            else -> Unit
        }
    }
}

/** An exhibitor stand as drawn on the map: pastel roof in the brand colour with the logo panel, fascia band, zone walls. */
@Composable
private fun StandSwatch(brand: Color, zone: Color) {
    Canvas(Modifier.size(36.dp, 28.dp)) {
        val r = CornerRadius(5f)
        val faceH = size.height - 8f
        drawRoundRect(lerp(zone, Color.White, 0.10f), topLeft = Offset(0f, 8f), size = Size(size.width, faceH), cornerRadius = r)
        drawRect(brand, topLeft = Offset(0f, faceH - 1f), size = Size(size.width, 4f))
        drawRoundRect(lerp(Color.White, brand, 0.30f), size = Size(size.width, faceH), cornerRadius = r)
        val plate = faceH * 0.62f
        val pl = (size.width - plate * 1.3f) / 2f
        val pt = (faceH - plate) / 2f
        drawRoundRect(Color.White, topLeft = Offset(pl, pt), size = Size(plate * 1.3f, plate), cornerRadius = CornerRadius(4f))
        drawCircle(brand, plate * 0.28f, Offset(size.width / 2f, pt + plate / 2f))
    }
}

/** One of the rendered landmark pictures, framed like the markers on the map. */
@Composable
private fun LandmarkSample(levelId: Int) {
    val context = LocalContext.current
    val picture = remember(levelId) {
        val id = if (levelId == 1) "CORE-HALL" else "SUM-HALL"
        runCatching { context.assets.open("landmarks/$id.webp").use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
    }
    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(Color.White).padding(2.dp)) {
        if (picture != null) Image(picture, null, Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
    }
}

/** A glazed dome with its ribs, the most recognisable of the landmark shapes. */
@Composable
private fun DomeSwatch(base: Color) {
    Canvas(Modifier.size(36.dp, 26.dp)) {
        val drum = size.height * 0.30f
        drawRect(lerp(base, Color.White, 0.15f), topLeft = Offset(2f, size.height - drum), size = Size(size.width - 4f, drum))
        val glass = Color(0xFFBFDDF5)
        drawArc(glass, 180f, 180f, useCenter = true, topLeft = Offset(2f, 2f), size = Size(size.width - 4f, (size.height - drum) * 2f - 4f))
        val cx = size.width / 2f
        val rib = Color.White.copy(alpha = 0.85f)
        drawLine(rib, Offset(cx, 3f), Offset(cx, size.height - drum), 1.5f)
        drawLine(rib, Offset(cx, 3f), Offset(cx - size.width * 0.28f, size.height - drum), 1.5f)
        drawLine(rib, Offset(cx, 3f), Offset(cx + size.width * 0.28f, size.height - drum), 1.5f)
    }
}

/** The route as drawn on the map: white casing, brand line and a direction chevron. */
@Composable
private fun RouteSample(color: Color) {
    Canvas(Modifier.size(36.dp, 14.dp)) {
        val y = size.height / 2
        drawLine(Color.White, Offset(2f, y), Offset(size.width - 2f, y), size.height, cap = StrokeCap.Round)
        drawLine(color, Offset(2f, y), Offset(size.width - 2f, y), size.height * 0.6f, cap = StrokeCap.Round)
        val cx = size.width / 2
        val d = size.height * 0.22f
        drawLine(Color.White, Offset(cx - d, y - d * 1.3f), Offset(cx + d * 0.8f, y), 3f, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(cx + d * 0.8f, y), Offset(cx - d, y + d * 1.3f), 3f, cap = StrokeCap.Round)
    }
}

@Composable
private fun LegendRow(title: String, body: String, swatch: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(48.dp), contentAlignment = Alignment.CenterStart) { swatch() }
        Column(Modifier.weight(1f)) {
            Text(title, style = NexusTheme.type.label, color = NexusTheme.colors.ink)
            Text(body, style = NexusTheme.type.caption, color = NexusTheme.colors.inkSoft)
        }
    }
}

/** "What's happening at …?" — scrub the expo clock; the map relights live rooms and switches to night after 18:30. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeSheet(ui: MapUiState, onPick: (Int, Int) -> Unit, onLive: () -> Unit, onDismiss: () -> Unit) {
    val c = NexusTheme.colors
    var minute by remember { mutableFloatStateOf(ui.minute.toFloat()) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.time_title), style = NexusTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(if (ui.simulatedClock) R.string.time_preview_body else R.string.time_live_body), style = NexusTheme.type.caption, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.venue.days.forEach { d -> FilterChip(d.label, d.index == ui.day, { onPick(d.index, minute.roundToInt()) }) }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fmtMin(minute.roundToInt()), style = NexusTheme.type.display, color = c.ink, modifier = Modifier.weight(1f))
                if (minute >= 18 * 60 + 30) Icon(Icons.Rounded.NightsStay, null, tint = c.gold)
            }
            Slider(
                value = minute,
                onValueChange = { v -> minute = (v / 15f).roundToInt() * 15f; onPick(ui.day, minute.roundToInt()) },
                valueRange = (8 * 60f)..(21 * 60f),
                colors = SliderDefaults.colors(thumbColor = c.ink, activeTrackColor = c.ink, inactiveTrackColor = c.line),
            )
            Row {
                Text("08:00", style = NexusTheme.type.caption, color = c.inkFaint, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.night_show_at), style = NexusTheme.type.caption, color = c.gold)
                Spacer(Modifier.weight(1f))
                Text("21:00", style = NexusTheme.type.caption, color = c.inkFaint)
            }
            Spacer(Modifier.height(18.dp))
            NexusButton(stringResource(R.string.time_now_live), { onLive(); onDismiss() }, tone = ButtonTone.Secondary, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
        }
    }
}
