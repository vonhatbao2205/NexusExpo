package com.nexus.expo.feature.agenda

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.AvatarStack
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.CollapsingLargeTitle
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.LiveDot
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.ProgressLine
import com.nexus.expo.designsystem.component.SearchField
import com.nexus.expo.designsystem.component.SegmentedTabs
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.component.TextAction
import com.nexus.expo.designsystem.component.rememberCollapsingHeaderState
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.LocalBottomChromeInset
import com.nexus.expo.designsystem.theme.LocalReduceMotion
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.Stagger
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.designsystem.theme.rememberStagger
import com.nexus.expo.designsystem.theme.staggered
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.venue.ExpoDay
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.SessionKind
import com.nexus.expo.ui.MainTab
import com.nexus.expo.ui.OnTabReselected
import com.nexus.expo.ui.hhmm
import com.nexus.expo.ui.sharedContainer
import com.nexus.expo.ui.rememberDayParts
import kotlinx.coroutines.launch
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.window.core.layout.WindowSizeClass

private val KINDS = listOf(SessionKind.KEYNOTE, SessionKind.TALK, SessionKind.PANEL, SessionKind.WORKSHOP, SessionKind.DEMO, SessionKind.SHOW)

/** Where a session sits relative to the expo clock. */
private enum class Phase { PAST, LIVE, UPCOMING }

/** One row of the timeline list. */
private sealed interface Line {
    val key: String
    data class Item(val session: Session, val showTime: Boolean, val lastInGroup: Boolean) : Line { override val key get() = session.id }
    data class Now(val minute: Int) : Line { override val key get() = "now" }
}

/**
 * Agenda: a three-day schedule laid out as a timeline (time column + rail + session cards), with an "All / My agenda"
 * switch, a red "now" line on the current day and a "Jump to now" pill when it scrolls out of view. Format and track
 * filters live in a sheet; the active ones show as removable chips under the switch.
 */
@Composable
fun AgendaScreen(onOpenSession: (String) -> Unit, vm: AgendaViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = state ?: return Box(Modifier.fillMaxSize().background(NexusTheme.colors.background))
    val c = NexusTheme.colors
    var searchOpen by rememberSaveable { mutableStateOf(ui.filter.query.isNotEmpty()) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val header = rememberCollapsingHeaderState(locked = searchOpen || ui.groups.isEmpty())
    // A short window (a phone in landscape) puts the days and the scope switch on one row inside the collapsing
    // header, so scrolling the timeline folds everything above it into the 52 dp bar.
    val shortWindow = !currentWindowAdaptiveInfo().windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND)
    val scopes = listOf(stringResource(R.string.agenda_all), stringResource(R.string.agenda_mine_count, ui.mineCount))
    val stagger = rememberStagger("agenda")
    OnTabReselected(MainTab.Agenda) { header.expand() }

    Column(
        Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)
            .nestedScroll(header.nestedScrollConnection),
    ) {
        CollapsingLargeTitle(
            title = stringResource(R.string.agenda_title),
            state = header,
            overline = stringResource(R.string.agenda_overline),
            actions = {
                IconCircle(
                    if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, stringResource(R.string.cd_agenda_search),
                    onClick = { if (searchOpen) vm.setQuery(""); searchOpen = !searchOpen },
                    background = if (searchOpen) c.signalSoft else c.surface, tint = if (searchOpen) c.signal else c.ink, size = 40.dp,
                    modifier = Modifier.nexusShadow(if (searchOpen) Elevation.None else Elevation.Low, CircleShape),
                )
                Box {
                    IconCircle(
                        Icons.Rounded.Tune, stringResource(R.string.cd_agenda_filter), onClick = { showFilters = true },
                        background = if (ui.filterCount > 0) c.signalSoft else c.surface, tint = if (ui.filterCount > 0) c.signal else c.ink,
                        size = 40.dp, modifier = Modifier.nexusShadow(if (ui.filterCount > 0) Elevation.None else Elevation.Low, CircleShape),
                    )
                    if (ui.filterCount > 0) {
                        Box(
                            Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(18.dp).clip(CircleShape)
                                .background(c.signal).border(2.dp, c.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${ui.filterCount}", style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.overline.fontSize), color = c.onSignal)
                        }
                    }
                }
            },
            collapsingContent = {
                if (shortWindow) {
                    Row(
                        Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ui.venue.days.forEachIndexed { i, d ->
                            DayPill(d, selected = d.index == ui.day, today = d.index == ui.nowDay, count = ui.dayCounts[d.index] ?: 0,
                                modifier = Modifier.weight(1f).staggered(stagger, i)) { vm.setDay(d.index) }
                        }
                        SegmentedTabs(scopes, selected = if (ui.filter.mineOnly) 1 else 0, onSelect = { vm.setMineOnly(it == 1) },
                            modifier = Modifier.weight(1.6f))
                    }
                }
            },
        )
        AnimatedVisibility(
            searchOpen,
            enter = fadeIn(tween(NexusMotion.MEDIUM)) + expandVertically(NexusMotion.layoutSpring()),
            exit = fadeOut(tween(NexusMotion.SHORT)) + shrinkVertically(NexusMotion.layoutSpring()),
        ) {
            SearchField(
                ui.filter.query, vm::setQuery, stringResource(R.string.agenda_search_hint),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), clearDescription = stringResource(R.string.cd_clear_search),
            )
        }
        if (!shortWindow) {
            Spacer(Modifier.height(10.dp))
            DayStrip(ui, stagger) { vm.setDay(it) }
            Spacer(Modifier.height(14.dp))
            SegmentedTabs(
                scopes,
                selected = if (ui.filter.mineOnly) 1 else 0,
                onSelect = { vm.setMineOnly(it == 1) },
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
            )
        }
        AnimatedVisibility(
            ui.filterCount > 0,
            enter = fadeIn(tween(NexusMotion.MEDIUM)) + expandVertically(NexusMotion.layoutSpring()),
            exit = fadeOut(tween(NexusMotion.SHORT)) + shrinkVertically(NexusMotion.layoutSpring()),
        ) {
            ActiveFilters(ui, vm)
        }
        Spacer(Modifier.height(4.dp))

        // Day changes slide horizontally in the direction of travel; filter changes within a day animate item by item.
        AnimatedContent(
            targetState = ui,
            contentKey = { it.day },
            transitionSpec = { daySlide(initialState.day, targetState.day) },
            label = "agendaDay",
            modifier = Modifier.fillMaxSize(),
        ) { dayUi ->
            DayTimeline(dayUi, onOpenSession, vm, stagger)
        }
    }

    if (showFilters) FilterSheet(ui, vm, onDismiss = { showFilters = false })
}

private fun daySlide(from: Int, to: Int): ContentTransform {
    val dir = if (to > from) 1 else -1
    return (
        slideInHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { dir * it / 5 } +
            fadeIn(tween(NexusMotion.MEDIUM, delayMillis = 50))
        ) togetherWith (
        slideOutHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { -dir * it / 6 } +
            fadeOut(tween(NexusMotion.SHORT))
        )
}

@Composable
private fun DayStrip(ui: AgendaUiState, stagger: Stagger, onSelect: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ui.venue.days.forEachIndexed { i, d ->
            DayCard(d, selected = d.index == ui.day, today = d.index == ui.nowDay, count = ui.dayCounts[d.index] ?: 0,
                modifier = Modifier.weight(1f).staggered(stagger, i)) { onSelect(d.index) }
        }
    }
}

/** One-line day chip for short windows: weekday and date, then "Today" or the session count. */
@Composable
private fun DayPill(day: ExpoDay, selected: Boolean, today: Boolean, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val parts = rememberDayParts(day)
    val bg by animateColorAsState(if (selected) c.signal else c.surface, tween(NexusMotion.MEDIUM), label = "dayPillBg")
    val fg by animateColorAsState(if (selected) c.onSignal else c.ink, tween(NexusMotion.MEDIUM), label = "dayPillFg")
    val sub by animateColorAsState(if (selected) c.onSignal.copy(alpha = 0.78f) else c.inkFaint, tween(NexusMotion.MEDIUM), label = "dayPillSub")
    Row(
        modifier
            .height(42.dp)
            .nexusShadow(if (selected) Elevation.Medium else Elevation.Low, NexusShapes.pill)
            .clip(NexusShapes.pill)
            .background(bg)
            .nexusClickable(pressedScale = 0.95f, haptic = !selected, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("${parts.weekday} ${parts.dayOfMonth}", style = NexusTheme.type.label, color = fg, maxLines = 1)
        Text(
            if (today) stringResource(R.string.agenda_today) else stringResource(R.string.agenda_sessions_count, count),
            style = NexusTheme.type.caption, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        if (today) LiveDot(if (selected) c.onSignal else c.live)
    }
}

@Composable
private fun DayCard(day: ExpoDay, selected: Boolean, today: Boolean, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val parts = rememberDayParts(day)
    val bg by animateColorAsState(if (selected) c.signal else c.surface, tween(NexusMotion.MEDIUM), label = "dayBg")
    val fg by animateColorAsState(if (selected) c.onSignal else c.ink, tween(NexusMotion.MEDIUM), label = "dayFg")
    val sub by animateColorAsState(if (selected) c.onSignal.copy(alpha = 0.78f) else c.inkFaint, tween(NexusMotion.MEDIUM), label = "daySub")
    Column(
        modifier
            .nexusShadow(if (selected) Elevation.Medium else Elevation.Low, NexusShapes.cardSmall)
            .clip(NexusShapes.cardSmall)
            .background(bg)
            .nexusClickable(pressedScale = 0.95f, haptic = !selected, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${parts.weekday} · ${parts.month}", style = NexusTheme.type.caption, color = sub, maxLines = 1, modifier = Modifier.weight(1f))
            if (today) LiveDot(if (selected) c.onSignal else c.live)
        }
        Text("${parts.dayOfMonth}", style = NexusTheme.type.headline, color = fg)
        Text(
            if (today) stringResource(R.string.agenda_today) else stringResource(R.string.agenda_sessions_count, count),
            style = NexusTheme.type.caption, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActiveFilters(ui: AgendaUiState, vm: AgendaViewModel) {
    LazyRow(
        contentPadding = PaddingValues(start = 20.dp, end = 12.dp, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(KINDS.filter { it in ui.filter.kinds }, key = { "k$it" }) { k ->
            FilterChip(kindLabel(k), true, { vm.toggleKind(k) }, icon = Icons.Rounded.Close, modifier = Modifier.animateItem())
        }
        items(ui.venue.zones.filter { it.id in ui.filter.tracks }, key = { "z${it.id}" }) { z ->
            FilterChip(z.shortName, true, { vm.toggleTrack(z.id) }, dot = hexColor(z.color), icon = Icons.Rounded.Close, modifier = Modifier.animateItem())
        }
        item(key = "clear") { TextAction(stringResource(R.string.clear), vm::clearTracksAndKinds, Modifier.animateItem()) }
    }
}

@Composable
private fun DayTimeline(ui: AgendaUiState, onOpenSession: (String) -> Unit, vm: AgendaViewModel, stagger: Stagger) {
    val c = NexusTheme.colors
    val rows = remember(ui.groups, ui.isToday, ui.nowMinute) { buildRows(ui) }
    val nowIndex = rows.indexOfFirst { it is Line.Now }
    val nextStart = remember(ui.groups, ui.nowMinute) { ui.groups.firstOrNull { it.first > ui.nowMinute }?.first }
    // Start today's timeline one row before "now". Tab reselection always goes to the first row.
    val firstShown = remember { (nowIndex - 1).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = firstShown)
    val scope = rememberCoroutineScope()

    if (ui.groups.isEmpty()) {
        if (ui.filter.mineOnly && ui.filter.query.isEmpty() && ui.filterCount == 0) {
            EmptyState(
                Icons.Rounded.EventNote, stringResource(R.string.agenda_mine_empty_title), stringResource(R.string.agenda_mine_empty_body),
                modifier = Modifier.padding(top = 24.dp),
                action = { NexusButton(stringResource(R.string.agenda_browse_all), { vm.setMineOnly(false) }, tone = ButtonTone.Signal, compact = true) },
            )
        } else {
            EmptyState(
                Icons.Rounded.EventBusy, stringResource(R.string.agenda_empty_title), stringResource(R.string.agenda_empty_body),
                modifier = Modifier.padding(top = 24.dp),
                action = { NexusButton(stringResource(R.string.clear_filters), vm::clear, compact = true) },
            )
        }
        return
    }

    val reduceMotion = LocalReduceMotion.current
    OnTabReselected(MainTab.Agenda) {
        if (reduceMotion) listState.scrollToItem(0) else listState.animateScrollToItem(0)
    }
    val bottomInset = LocalBottomChromeInset.current
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 12.dp, bottom = bottomInset + 84.dp)) {
            itemsIndexed(rows, key = { _, it -> it.key }, contentType = { _, it -> if (it is Line.Now) 0 else 1 }) { index, row ->
                val entrance = Modifier.staggered(stagger, index - firstShown + 3)
                when (row) {
                    is Line.Now -> NowLine(row.minute, nextStart, entrance.animateItem(placementSpec = NexusMotion.itemPlacement))
                    is Line.Item -> {
                        val s = row.session
                        val phase = phaseOf(ui, s)
                        TimelineItem(
                            ui, s, phase, row.showTime, row.lastInGroup,
                            onClick = { onOpenSession(s.id) }, onPlan = { vm.togglePlan(s.id) },
                            modifier = entrance.animateItem(placementSpec = NexusMotion.itemPlacement),
                        )
                    }
                }
            }
        }
        JumpToNow(listState, nowIndex, ui.nowMinute, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + 14.dp)) {
            scope.launch { listState.animateScrollToItem((nowIndex - 1).coerceAtLeast(0)) }
        }
        // soft fade where the list scrolls under the header
        Box(
            Modifier.fillMaxWidth().height(10.dp).drawBehind {
                drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.background, c.background.copy(alpha = 0f))))
            },
        )
    }
}

private fun buildRows(ui: AgendaUiState): List<Line> {
    val out = ArrayList<Line>()
    var nowPlaced = !ui.isToday
    for ((start, sessions) in ui.groups) {
        if (!nowPlaced && start > ui.nowMinute) { out += Line.Now(ui.nowMinute); nowPlaced = true }
        sessions.forEachIndexed { i, s -> out += Line.Item(s, showTime = i == 0, lastInGroup = i == sessions.lastIndex) }
    }
    if (!nowPlaced) out += Line.Now(ui.nowMinute)
    return out
}

private fun phaseOf(ui: AgendaUiState, s: Session): Phase = when {
    ui.day < ui.nowDay -> Phase.PAST
    ui.day > ui.nowDay -> Phase.UPCOMING
    s.endMin <= ui.nowMinute -> Phase.PAST
    ui.nowMinute >= s.startMin -> Phase.LIVE
    else -> Phase.UPCOMING
}

@Composable
private fun JumpToNow(listState: LazyListState, nowIndex: Int, minute: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val direction by remember(nowIndex) {
        derivedStateOf {
            if (nowIndex < 0) 0 else {
                val visible = listState.layoutInfo.visibleItemsInfo
                when {
                    visible.isEmpty() -> 0
                    nowIndex < visible.first().index -> -1
                    nowIndex > visible.last().index -> 1
                    else -> 0
                }
            }
        }
    }
    AnimatedVisibility(
        direction != 0, modifier = modifier,
        enter = fadeIn(tween(NexusMotion.MEDIUM)) + slideInVertically(NexusMotion.layoutSpring()) { it } + scaleIn(initialScale = 0.9f),
        exit = fadeOut(tween(NexusMotion.SHORT)) + slideOutVertically(tween(NexusMotion.SHORT)) { it / 2 } + scaleOut(targetScale = 0.9f),
    ) {
        Row(
            Modifier.nexusShadow(Elevation.High, NexusShapes.pill).clip(NexusShapes.pill).background(c.ink)
                .nexusClickable(pressedScale = 0.94f, haptic = true, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveDot(c.live)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.agenda_jump_now) + " · " + hhmm(minute), style = NexusTheme.type.label, color = c.onInk)
            Spacer(Modifier.width(4.dp))
            Icon(if (direction < 0) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = c.onInk, modifier = Modifier.size(18.dp))
        }
    }
}

private val TIME_COL = 52.dp
private val RAIL_COL = 18.dp

@Composable
private fun NowLine(minute: Int, nextStart: Int?, modifier: Modifier = Modifier) {
    val live = NexusTheme.colors.live
    Row(modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            hhmm(minute), style = NexusTheme.type.code, color = live,
            modifier = Modifier.width(TIME_COL).padding(start = 8.dp),
        )
        Box(Modifier.width(RAIL_COL), contentAlignment = Alignment.Center) { LiveDot(live, Modifier.graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }) }
        Box(Modifier.weight(1f).height(2.dp).clip(NexusShapes.pill).background(live))
        if (nextStart != null && nextStart - minute <= 120) {
            Text(
                stringResource(R.string.agenda_next_in, nextStart - minute), style = NexusTheme.type.caption, color = Color.White, maxLines = 1,
                modifier = Modifier.clip(NexusShapes.pill).background(live).padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun TimelineItem(
    ui: AgendaUiState,
    s: Session,
    phase: Phase,
    showTime: Boolean,
    lastInGroup: Boolean,
    onClick: () -> Unit,
    onPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = NexusTheme.colors
    val railColor = if (phase == Phase.PAST) c.line else c.lineStrong
    val dotColor = when (phase) {
        Phase.LIVE -> c.live
        Phase.UPCOMING -> c.signal
        Phase.PAST -> c.inkFaint
    }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(TIME_COL).padding(start = 8.dp, top = 14.dp)) {
            if (showTime) {
                Text(hhmm(s.startMin), style = NexusTheme.type.titleSmall.copy(fontFamily = NexusTheme.type.code.fontFamily),
                    color = if (phase == Phase.PAST) c.inkFaint else c.ink)
            }
        }
        // rail: continuous line with a dot at the first card of each time slot
        Box(
            Modifier.width(RAIL_COL).fillMaxHeight().drawBehind {
                val x = size.width / 2f
                val top = if (showTime) 24.dp.toPx() else 0f
                drawLine(railColor, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx(),
                    pathEffect = if (phase == Phase.PAST) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())) else null)
                if (showTime) {
                    drawCircle(c.background, 7.dp.toPx(), Offset(x, top))
                    drawCircle(dotColor, 4.5.dp.toPx(), Offset(x, top))
                }
            },
        )
        Box(Modifier.weight(1f).padding(start = 6.dp, bottom = if (lastInGroup) 18.dp else 10.dp)) {
            SessionCard(ui, s, phase, onClick, onPlan)
        }
    }
}

@Composable
private fun SessionCard(ui: AgendaUiState, s: Session, phase: Phase, onClick: () -> Unit, onPlan: () -> Unit) {
    val c = NexusTheme.colors
    val zone = ui.venue.zoneById[s.zoneId]
    val zc = zone?.let { hexColor(it.color) } ?: c.signal
    val zoneText = lerp(zc, c.ink, if (c.isDark) 0f else 0.22f)
    val room = ui.venue.objectById[s.objectId]
    val reg = ui.registrations[s.id]
    val left = ui.seats[s.id]?.seatsLeft ?: (s.capacity - s.registeredBase)
    val planned = s.id in ui.planned
    val live = phase == Phase.LIVE
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (phase == Phase.PAST) 0.62f else 1f }
            .sharedContainer("session-${s.id}", NexusShapes.card)
            .nexusShadow(if (live) Elevation.Medium else Elevation.Low, NexusShapes.card)
            .clip(NexusShapes.card)
            .background(c.surface)
            .then(if (live) Modifier.border(1.5.dp, c.live.copy(alpha = 0.45f), NexusShapes.card) else Modifier)
            .nexusClickable(pressedScale = 0.98f, onClick = onClick)
            .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(zc))
            Spacer(Modifier.width(7.dp))
            Text(
                (kindLabel(s.kind) + " · " + zone?.shortName.orEmpty()).uppercase(), style = NexusTheme.type.overline, color = zoneText,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (s.language == "VI") {
                Text("VI", style = NexusTheme.type.overline, color = c.inkSoft,
                    modifier = Modifier.clip(NexusShapes.chip).background(c.surfaceMuted).padding(horizontal = 6.dp, vertical = 2.dp))
                Spacer(Modifier.width(4.dp))
            }
            IconCircle(
                if (planned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, stringResource(R.string.add_to_plan),
                onClick = onPlan, background = if (planned) c.signalSoft else Color.Transparent, tint = if (planned) c.signal else c.inkSoft, size = 36.dp,
            )
        }
        Text(
            s.title, style = NexusTheme.type.titleSmall, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 6.dp),
        )
        Spacer(Modifier.height(8.dp))
        MetaLine(Icons.Rounded.Schedule, "${hhmm(s.startMin)} – ${hhmm(s.endMin)} · " + stringResource(R.string.agenda_duration, s.durationMin))
        Spacer(Modifier.height(3.dp))
        MetaLine(Icons.Rounded.Place, listOfNotNull(room?.name, room?.code?.let { "($it)" }).joinToString(" "))
        if (live) {
            Spacer(Modifier.height(12.dp))
            val progress = (ui.nowMinute - s.startMin).toFloat() / s.durationMin.coerceAtLeast(1)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                ProgressLine(progress, c.live, Modifier.weight(1f))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.agenda_min_left, s.endMin - ui.nowMinute), style = NexusTheme.type.caption, color = c.live)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
            val speakers = s.speakerIds.mapNotNull { ui.venue.speakerById[it] }
            if (speakers.isNotEmpty()) {
                AvatarStack(speakers.map { it.name to hexColor(it.avatarColor) }, size = 22.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    speakers.first().name + if (speakers.size > 1) " +${speakers.size - 1}" else "",
                    style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.width(8.dp))
            when {
                reg?.status == RegistrationStatus.REGISTERED -> StatusPill(stringResource(R.string.registered), StatusTone.Info, solid = true)
                reg?.status == RegistrationStatus.WAITLISTED -> StatusPill(stringResource(R.string.waitlisted), StatusTone.Caution)
                live -> StatusPill(stringResource(R.string.status_live), StatusTone.Live, solid = true)
                phase == Phase.PAST -> StatusPill(stringResource(R.string.status_ended), StatusTone.Neutral)
                left <= 0 -> StatusPill(stringResource(R.string.status_full_waitlist), StatusTone.Negative)
                left < s.capacity * 0.15 -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Caution)
                else -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Positive)
            }
        }
    }
}

@Composable
private fun MetaLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val c = NexusTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c.inkFaint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterSheet(ui: AgendaUiState, vm: AgendaViewModel, onDismiss: () -> Unit) {
    val c = NexusTheme.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val count = ui.groups.sumOf { it.second.size }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = c.surface, shape = NexusShapes.sheet) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.agenda_filter_title), style = NexusTheme.type.title, color = c.ink, modifier = Modifier.weight(1f))
                if (ui.filterCount > 0) TextAction(stringResource(R.string.clear), vm::clearTracksAndKinds)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.agenda_format).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KINDS.forEach { k -> FilterChip(kindLabel(k), k in ui.filter.kinds, { vm.toggleKind(k) }) }
            }
            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.agenda_track).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.venue.zones.filter { it.id != "LAUNCHPAD" }.forEach { z ->
                    FilterChip(z.shortName, z.id in ui.filter.tracks, { vm.toggleTrack(z.id) }, dot = hexColor(z.color))
                }
            }
            Spacer(Modifier.height(26.dp))
            NexusButton(
                stringResource(R.string.agenda_show_results, count),
                onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
                tone = ButtonTone.Signal, modifier = Modifier.fillMaxWidth(), enabled = count > 0,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
internal fun kindLabel(k: SessionKind) = stringResource(when (k) {
    SessionKind.KEYNOTE -> R.string.kind_keynote; SessionKind.TALK -> R.string.kind_talk; SessionKind.PANEL -> R.string.kind_panel
    SessionKind.WORKSHOP -> R.string.kind_workshop; SessionKind.DEMO -> R.string.kind_demo; SessionKind.SHOW -> R.string.kind_show
})
