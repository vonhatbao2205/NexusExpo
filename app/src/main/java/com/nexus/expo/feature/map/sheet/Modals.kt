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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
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

/** Legend: explains every colour, symbol and state used on the canvas. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LegendSheet(venue: Venue, levelId: Int, onDismiss: () -> Unit) {
    val c = NexusTheme.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.legend), style = NexusTheme.type.headline, color = c.ink)
            Spacer(Modifier.height(14.dp))
            SectionHeader(stringResource(R.string.legend_states))
            val base = Color(0xFF4C6FFF)
            LegendRow(stringResource(R.string.legend_open), stringResource(R.string.legend_open_d)) { Swatch(base, Swatch.Open) }
            LegendRow(stringResource(R.string.legend_limited), stringResource(R.string.legend_limited_d)) { Swatch(base, Swatch.Limited) }
            LegendRow(stringResource(R.string.legend_full), stringResource(R.string.legend_full_d)) { Swatch(base, Swatch.Full) }
            LegendRow(stringResource(R.string.legend_closed), stringResource(R.string.legend_closed_d)) { Swatch(base, Swatch.Closed) }
            LegendRow(stringResource(R.string.legend_selected), stringResource(R.string.legend_selected_d)) { Swatch(base, Swatch.Selected) }
            LegendRow(stringResource(R.string.legend_dimmed), stringResource(R.string.legend_dimmed_d)) { Swatch(base, Swatch.Dimmed) }
            Spacer(Modifier.height(10.dp))
            SectionHeader(stringResource(R.string.legend_markers))
            LegendRow(stringResource(R.string.legend_plan_pin), stringResource(R.string.legend_plan_pin_d)) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(c.signal), contentAlignment = Alignment.Center) { Text("1", style = NexusTheme.type.code, color = Color.White) }
            }
            LegendRow(stringResource(R.string.status_live), stringResource(R.string.legend_live_d)) { StatusPill("LIVE", StatusTone.Live, solid = true) }
            LegendRow(stringResource(R.string.legend_route), stringResource(R.string.legend_route_d)) {
                Canvas(Modifier.size(34.dp, 12.dp)) {
                    drawLine(Color(0xFF3B4BFF), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 8f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f)))
                }
            }
            LegendRow(stringResource(R.string.legend_dots), stringResource(R.string.legend_dots_d)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFF59E0B)))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE5484D)))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF5C8A)))
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionHeader(stringResource(R.string.legend_districts))
            Spacer(Modifier.height(8.dp))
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

@Composable
private fun Swatch(base: Color, kind: Swatch) {
    Canvas(Modifier.size(34.dp, 24.dp)) {
        val top = when (kind) {
            Swatch.Open, Swatch.Dimmed -> androidx.compose.ui.graphics.lerp(base, Color.White, 0.28f)
            Swatch.Limited -> androidx.compose.ui.graphics.lerp(base, Color.White, 0.42f)
            Swatch.Full -> androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.lerp(base, Color(0xFF8E8A84), 0.62f), Color.White, 0.18f)
            Swatch.Closed -> Color(0xFFDAD5CC)
            Swatch.Selected -> base
        }
        val alpha = if (kind == Swatch.Dimmed) 0.18f else 1f
        val r = androidx.compose.ui.geometry.CornerRadius(6f)
        drawRoundRect(androidx.compose.ui.graphics.lerp(base, Color.Black, 0.25f), topLeft = Offset(0f, 6f), cornerRadius = r, alpha = alpha)
        drawRoundRect(top, size = androidx.compose.ui.geometry.Size(size.width, size.height - 6f), cornerRadius = r, alpha = alpha)
        when (kind) {
            Swatch.Limited -> drawRoundRect(Color(0xFFF59E0B), size = androidx.compose.ui.geometry.Size(size.width, size.height - 6f), cornerRadius = r, style = Stroke(4f))
            Swatch.Full -> { var x = -size.height; while (x < size.width) { drawLine(Color.Black.copy(alpha = 0.25f), Offset(x, size.height - 6f), Offset(x + size.height, 0f), 2f); x += 7f } }
            Swatch.Closed -> drawRoundRect(Color.Black.copy(alpha = 0.4f), size = androidx.compose.ui.geometry.Size(size.width, size.height - 6f), cornerRadius = r,
                style = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
            Swatch.Selected -> {
                drawRoundRect(Color.White, size = androidx.compose.ui.geometry.Size(size.width, size.height - 6f), cornerRadius = r, style = Stroke(7f))
                drawRoundRect(Color(0xFF3B4BFF), size = androidx.compose.ui.geometry.Size(size.width, size.height - 6f), cornerRadius = r, style = Stroke(3.5f))
            }
            else -> Unit
        }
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
