package com.nexus.expo.feature.map

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.Hairline
import com.nexus.expo.designsystem.component.rememberQueryFieldState
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusGlass
import com.nexus.expo.model.venue.Level
import dev.chrisbanes.haze.HazeState

private val CardShape = RoundedCornerShape(26.dp)
private val CapsuleShape = RoundedCornerShape(22.dp)
private val PillShape = RoundedCornerShape(24.dp)

/** Height of the folded [SearchPill]; the map is framed below it. */
internal val SearchPillHeight = 48.dp

/**
 * One frosted card for everything at the top of the map: the search field and, under it, the quick filters.
 * A single glass surface is cheaper than a stack of floating pills and reads as one search area. It is opened from
 * [SearchPill] and folds back with [onCollapse]; [autoFocus] puts the cursor in the field when the visitor opened
 * it to type.
 */
@Composable
internal fun SearchCard(
    ui: MapUiState,
    vm: MapViewModel,
    haze: () -> HazeState?,
    onSubmit: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenTime: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    Column(modifier.nexusGlass(haze(), CardShape, Elevation.Medium)) {
        SearchRow(ui.saved.filter.query, vm::setQuery, onSubmit, onCollapse, autoFocus)
        Hairline(Modifier.padding(horizontal = 16.dp))
        QuickFilters(ui, vm, onOpenFilters, onOpenTime)
    }
}

@Composable
private fun SearchRow(query: String, onQuery: (String) -> Unit, onSubmit: () -> Unit, onCollapse: () -> Unit, autoFocus: Boolean) {
    val c = NexusTheme.colors
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val field = rememberQueryFieldState(query)
    LaunchedEffect(autoFocus) { if (autoFocus) requester.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .nexusClickable(pressedScale = 1f) { requester.requestFocus() }
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (field.value.text.isEmpty()) Text(stringResource(R.string.search_hint), style = NexusTheme.type.body, color = c.inkSoft, maxLines = 1)
            BasicTextField(
                value = field.value,
                onValueChange = { field.onEdit(it, onQuery) },
                singleLine = true,
                textStyle = NexusTheme.type.body.copy(color = c.ink),
                cursorBrush = SolidColor(c.signal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
            )
        }
        if (field.value.text.isNotEmpty()) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).nexusClickable { onQuery(""); focus.clearFocus() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, stringResource(R.string.cd_clear_search), tint = c.inkSoft, modifier = Modifier.size(18.dp))
            }
        }
        Box(
            Modifier.size(36.dp).clip(CircleShape).nexusClickable { focus.clearFocus(); onCollapse() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.cd_collapse_search), tint = c.inkSoft, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * The search card folded into one small glass capsule, so the map keeps the screen until the visitor wants to
 * search: a search button and the expo clock. While a query or filter narrows the map, the button shows the result
 * count and the number of conditions and a clear button sits beside it, so what is applied stays visible and can be
 * removed without opening the card.
 */
@Composable
internal fun SearchPill(
    ui: MapUiState,
    haze: () -> HazeState?,
    onExpand: () -> Unit,
    onClear: () -> Unit,
    onOpenTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = NexusTheme.colors
    val f = ui.saved.filter
    val label = if (f.isActive) stringResource(R.string.results_count, ui.resultIds.size) else stringResource(R.string.search_open)
    val description = if (f.isActive) stringResource(R.string.cd_search_applied, ui.resultIds.size, f.conditionCount)
        else stringResource(R.string.search_open)
    Row(modifier.height(SearchPillHeight).nexusGlass(haze(), PillShape, Elevation.Medium), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .fillMaxHeight()
                .clip(PillShape)
                .nexusClickable(haptic = true, onClick = onExpand)
                .semantics { contentDescription = description }
                .padding(start = 14.dp, end = if (f.isActive) 6.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Search, null, tint = if (f.isActive) c.signal else c.ink, modifier = Modifier.size(20.dp))
            Text(label, style = NexusTheme.type.label, color = c.ink, maxLines = 1)
            if (f.isActive) {
                Box(Modifier.height(18.dp).clip(CircleShape).background(c.signal).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text("${f.conditionCount}", style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.overline.fontSize), color = c.onSignal)
                }
            }
        }
        if (f.isActive) {
            Box(Modifier.size(36.dp).clip(CircleShape).nexusClickable(onClick = onClear), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, stringResource(R.string.clear_filters), tint = c.inkSoft, modifier = Modifier.size(18.dp))
            }
        }
        Box(Modifier.width(1.dp).height(22.dp).background(c.line))
        Row(
            Modifier
                .fillMaxHeight()
                .clip(PillShape)
                .nexusClickable(onClick = onOpenTime)
                .padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Schedule, null, tint = if (ui.simulatedClock) c.signal else c.inkSoft, modifier = Modifier.size(18.dp))
            Text("${ui.dayLabel.substringBefore(' ')} · ${ui.clockLabel}", style = NexusTheme.type.label, color = c.ink, maxLines = 1)
        }
    }
}

@Composable
private fun QuickFilters(ui: MapUiState, vm: MapViewModel, onOpenFilters: () -> Unit, onOpenTime: () -> Unit) {
    val f = ui.saved.filter
    val zones = ui.venue.zones.filter { it.levelId == ui.saved.levelId && it.id != "CORE" }
    LazyRow(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "time") {
            FilterChip(
                text = "${ui.dayLabel.substringBefore(' ')} · ${ui.clockLabel}",
                selected = ui.simulatedClock, onClick = onOpenTime, icon = Icons.Rounded.Schedule,
            )
        }
        item(key = "filters") {
            FilterChip(
                text = stringResource(R.string.filters), selected = f.isActive, onClick = onOpenFilters,
                icon = Icons.Rounded.Tune, trailingCount = if (f.isActive) f.conditionCount else null,
            )
        }
        if (f.isActive) {
            item(key = "clear") {
                FilterChip(text = stringResource(R.string.results_count, ui.resultIds.size) + " · " + stringResource(R.string.clear),
                    selected = false, onClick = vm::clearFilter, icon = Icons.Rounded.Close)
            }
        }
        item(key = "live") {
            FilterChip(stringResource(R.string.status_live_now), StatusFilter.LIVE_NOW in f.statuses, { vm.toggleStatus(StatusFilter.LIVE_NOW) },
                dot = NexusTheme.colors.live)
        }
        item(key = "available") {
            FilterChip(stringResource(R.string.status_available), StatusFilter.AVAILABLE in f.statuses, { vm.toggleStatus(StatusFilter.AVAILABLE) },
                dot = NexusTheme.colors.success)
        }
        items(zones, key = { it.id }) { z ->
            FilterChip(z.shortName, z.id in f.zones, { vm.toggleZone(z.id) }, dot = hexColor(z.color))
        }
    }
}

/** Vertical glass segmented control for the levels; the brand thumb springs to the selected level. */
@Composable
internal fun LevelSwitcher(levels: List<Level>, current: Int, onSelect: (Int) -> Unit, haze: () -> HazeState?) {
    val c = NexusTheme.colors
    val ordered = levels.sortedByDescending { it.id }
    val index = ordered.indexOfFirst { it.id == current }.coerceAtLeast(0)
    val item = 40.dp
    val thumbY by animateDpAsState(item * index, NexusMotion.layoutSpring(), label = "levelThumb")
    Box(Modifier.width(48.dp).nexusGlass(haze(), CapsuleShape, Elevation.Medium).padding(4.dp)) {
        Box(Modifier.offset(y = thumbY).size(item).clip(RoundedCornerShape(18.dp)).background(c.signal))
        Column {
            ordered.forEach { level ->
                val id = level.id
                val on = id == current
                val tint by animateFloatAsState(if (on) 1f else 0f, label = "levelTint")
                Box(
                    Modifier
                        .size(item)
                        .clip(RoundedCornerShape(18.dp))
                        .semantics { selected = on; contentDescription = "${level.shortName} · ${level.name}" }
                        .nexusClickable(role = Role.Tab, haptic = true) { onSelect(id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(level.shortName, style = NexusTheme.type.code, color = androidx.compose.ui.graphics.lerp(c.inkSoft, c.onSignal, tint))
                }
            }
        }
    }
}

/** A grouped glass capsule of map tools separated by hairlines, instead of a column of identical circles. */
@Composable
internal fun ToolCapsule(haze: () -> HazeState?, tools: List<MapTool>) {
    Column(Modifier.width(48.dp).nexusGlass(haze(), CapsuleShape, Elevation.Medium), horizontalAlignment = Alignment.CenterHorizontally) {
        tools.forEachIndexed { i, t ->
            if (i > 0) Hairline(Modifier.padding(horizontal = 10.dp))
            ToolButton(t)
        }
    }
}

/** One tool of the capsule; [active] tints it with the brand colour. */
internal class MapTool(val icon: ImageVector, val description: String, val active: Boolean = false, val onClick: () -> Unit)

@Composable
private fun ToolButton(t: MapTool) {
    val c = NexusTheme.colors
    Box(
        Modifier.size(48.dp).nexusClickable(haptic = true, onClick = t.onClick).semantics { contentDescription = t.description },
        contentAlignment = Alignment.Center,
    ) {
        if (t.active) Box(Modifier.size(34.dp).clip(CircleShape).background(c.signalSoft))
        Icon(t.icon, null, tint = if (t.active) c.signal else c.ink, modifier = Modifier.size(21.dp))
    }
}

/** A single glass round button: the recenter control, riding on the sheet when narrow and in the tools column when wide. */
@Composable
internal fun GlassRoundButton(haze: () -> HazeState?, icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(48.dp)
            .nexusGlass(haze(), RoundedCornerShape(24.dp), Elevation.Medium)
            .nexusClickable(haptic = true, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = NexusTheme.colors.ink, modifier = Modifier.size(22.dp))
    }
}
