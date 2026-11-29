package com.nexus.expo.feature.map.sheet

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ActionTile
import com.nexus.expo.designsystem.component.CodeTag
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.SegmentedTabs
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.feature.map.SheetTab
import com.nexus.expo.feature.map.StatusFilter
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.VenueObject

/** Height of the sheet header (place card or summary); fixed so the peek never jumps when the selection changes. */
val SheetHeaderHeight: Dp = 194.dp
val SheetHeaderHeightCompact: Dp = 84.dp

/**
 * Wide layout with a place selected: the compact place card is the code line (32 dp), the title and the status row,
 * taller than [SheetHeaderHeightCompact]. Its text lines grow with the font scale, so they are added in sp.
 */
@Composable
fun sheetHeaderHeightCompactPlace(): Dp = with(LocalDensity.current) { 58.dp + 26.sp.toDp() + 16.sp.toDp() }
/** The collapsed summary: one line with the plan (or search) at a glance. */
val SheetHeaderHeightMini: Dp = 52.dp

/** AnimatedContent key of the one-line summary (never a venue object id). */
private const val MINI_SUMMARY = "\u0000mini"

/**
 * The map's place sheet.
 * * Collapsed (peek): a place card for the selected object — code, district and level, name, status and one key
 *   fact, and a row of actions with a single primary one (Google Maps / Fly Delta pattern) — or, without a
 *   selection, a summary of the plan or of the search with shortcuts. The summary folds into a one-line bar
 *   (chevron or a swipe down on the sheet) and stays folded until the visitor opens it again; a selected place
 *   still shows its full card.
 * * Pulled up: tabs Explore (live now, up next, districts), Details (the selected object) and Plan. The tabbed part
 *   fades in with [contentAlpha] (read in the draw phase), so nothing peeks out under the floating tab bar.
 *
 * [headerHeight] is animated by the screen together with the peek, so the header and the sheet edge move as one.
 */
@Composable
fun MapSheetContent(
    ui: MapUiState,
    viewModel: MapViewModel,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenFilters: () -> Unit,
    onOpenLegend: () -> Unit,
    contentAlpha: () -> Float,
    headerHeight: Dp,
    compact: Boolean = false,
    instantHeaderSwap: () -> Boolean = { false },
) {
    val collapsed = ui.saved.summaryCollapsed
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.padding(horizontal = 20.dp).height(headerHeight).clipToBounds()) {
            AnimatedContent(
                targetState = ui.selected?.id ?: if (collapsed) MINI_SUMMARY else null,
                transitionSpec = {
                    if (instantHeaderSwap()) (EnterTransition.None togetherWith ExitTransition.None) using null
                    else NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut
                },
                // each header keeps its natural height while the box around it grows or shrinks
                modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true),
                label = "sheetHeader",
            ) { id ->
                val sel = id?.takeIf { it != MINI_SUMMARY }?.let { ui.venue.objectById[it] }
                when {
                    sel != null -> PlaceHeader(ui, sel, viewModel, onExpand, compact)
                    id == MINI_SUMMARY -> MiniSummary(ui) { viewModel.setSummaryCollapsed(false) }
                    else -> SummaryHeader(ui, viewModel, onExpand, onOpenFilters, onOpenLegend, compact)
                }
            }
        }
        Column(Modifier.graphicsLayer { alpha = if (expanded) 1f else contentAlpha() }) {
            SegmentedTabs(
                options = listOf(
                    stringResource(R.string.tab_explore),
                    stringResource(R.string.tab_details),
                    stringResource(R.string.tab_plan, ui.plan.size),
                ),
                selected = ui.saved.sheetTab.ordinal,
                onSelect = { i ->
                    val tab = SheetTab.entries[i]
                    if (tab != SheetTab.DETAILS || ui.selected != null) viewModel.setSheetTab(tab)
                    onExpand()
                },
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            AnimatedContent(
                targetState = if (ui.saved.sheetTab == SheetTab.DETAILS && ui.selected == null) SheetTab.EXPLORE else ui.saved.sheetTab,
                transitionSpec = { NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut },
                label = "sheetTab",
            ) { tab ->
                when (tab) {
                    SheetTab.EXPLORE -> ExploreTab(ui, viewModel)
                    SheetTab.DETAILS -> DetailsTab(ui, viewModel, onOpenSession)
                    SheetTab.PLAN -> PlanTab(ui, viewModel)
                }
            }
        }
    }
}

/** Place card: who and where, current state, and the actions — "Add to plan" is the one primary action. */
@Composable
private fun PlaceHeader(ui: MapUiState, o: VenueObject, vm: MapViewModel, onExpand: () -> Unit, compact: Boolean) {
    val c = NexusTheme.colors
    val context = LocalContext.current
    val zone = ui.venue.zoneById[o.zoneId]
    val facts = ui.facts[o.id]
    val ex = o.exhibitorId?.let { ui.venue.exhibitorById[it] }
    val zc = zone?.let { hexColor(it.color) } ?: c.ink
    val inPlan = ui.plan.any { it.item.itemId == o.id }
    val favourite = facts?.favorite == true
    val shareText = stringResource(R.string.share_text, o.name, o.code, ui.venue.name)
    Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CodeTag(o.code, zc)
            Spacer(Modifier.width(8.dp))
            Text(
                listOfNotNull(zone?.name, ui.venue.levels.firstOrNull { it.id == o.levelId }?.let { "${it.shortName} · ${it.name}" })
                    .joinToString(" · "),
                style = NexusTheme.type.caption, color = c.inkSoft, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            IconCircle(Icons.Rounded.Close, stringResource(R.string.cd_deselect), onClick = vm::clearSelection, size = 32.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(ex?.name ?: o.name, style = NexusTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (facts != null) StatusChip(o.kind, facts)
            if (facts?.matches == false) StatusPill(stringResource(R.string.hidden_by_filter), StatusTone.Neutral)
            Text(keyFact(ui, o), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (compact) return@Column
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            val tile = Modifier.weight(1f)
            if (o.kind != ObjectKind.SERVICE) {
                ActionTile(if (inPlan) Icons.Rounded.Check else Icons.Rounded.AddLocationAlt,
                    stringResource(if (inPlan) R.string.in_plan else R.string.add_to_plan), { vm.togglePlan(o.id) }, tile,
                    primary = !inPlan, selected = inPlan)
                ActionTile(if (favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.favorite),
                    { vm.toggleFavorite(o.id) }, tile, selected = favourite)
            }
            ActionTile(Icons.Rounded.MyLocation, stringResource(R.string.locate), { vm.focus(o.id, openDetails = false) }, tile,
                primary = o.kind == ObjectKind.SERVICE)
            ActionTile(Icons.Rounded.Share, stringResource(R.string.share), {
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, shareText) }
                context.startActivity(Intent.createChooser(send, null))
            }, tile)
            if (o.kind == ObjectKind.SERVICE) Spacer(Modifier.weight(2f))
        }
    }
}

/** The one fact a visitor wants next to the status: what the stand does, what is on stage, how many seats. */
@Composable
private fun keyFact(ui: MapUiState, o: VenueObject): String {
    val facts = ui.facts[o.id]
    return when (o.kind) {
        ObjectKind.BOOTH, ObjectKind.PAVILION -> o.exhibitorId?.let { ui.venue.exhibitorById[it]?.category }.orEmpty()
        ObjectKind.HALL, ObjectKind.STAGE -> {
            val s = facts?.live ?: facts?.next
            if (s == null) stringResource(R.string.people, o.capacity)
            else "${fmtMin(s.startMin)}–${fmtMin(s.endMin)} · ${s.title}"
        }
        ObjectKind.MEETING_ROOM -> stringResource(R.string.people, o.capacity)
        ObjectKind.SERVICE -> o.description
    }
}

@Composable
private fun summaryTitle(ui: MapUiState): String = when {
    ui.saved.filter.isActive -> stringResource(R.string.results_title, ui.resultIds.size)
    ui.plan.isNotEmpty() -> stringResource(R.string.plan_summary_title, ui.plan.size)
    else -> stringResource(R.string.welcome_title)
}

@Composable
private fun summarySubtitle(ui: MapUiState): String = when {
    ui.saved.filter.isActive -> stringResource(R.string.results_hint)
    ui.tour != null -> stringResource(R.string.plan_summary_sub, ui.tour.totalWalkMin.toInt().coerceAtLeast(1), ui.tour.totalLengthM.toInt())
    else -> stringResource(R.string.gesture_hint)
}

/** Without a selection: the plan (or search) at a glance and shortcuts to the plan, live stages, filters and legend. */
@Composable
private fun SummaryHeader(
    ui: MapUiState,
    vm: MapViewModel,
    onExpand: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenLegend: () -> Unit,
    compact: Boolean,
) {
    val c = NexusTheme.colors
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
            // the end padding keeps the overline and the title clear of the collapse button
            Text(stringResource(R.string.sheet_overline, ui.dayLabel, ui.clockLabel).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint,
                modifier = Modifier.padding(end = 44.dp))
            Spacer(Modifier.height(4.dp))
            Text(summaryTitle(ui), style = NexusTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 44.dp))
            Spacer(Modifier.height(4.dp))
            Text(summarySubtitle(ui), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (compact) return@Column
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                val tile = Modifier.weight(1f)
                val live = StatusFilter.LIVE_NOW in ui.saved.filter.statuses
                ActionTile(Icons.Rounded.Route, stringResource(R.string.tab_plan, ui.plan.size), {
                    vm.setSheetTab(SheetTab.PLAN); onExpand()
                }, tile, primary = ui.plan.isNotEmpty())
                ActionTile(Icons.Rounded.Sensors, stringResource(R.string.status_live_now), { vm.toggleStatus(StatusFilter.LIVE_NOW) }, tile,
                    selected = live)
                ActionTile(Icons.Rounded.Tune, stringResource(R.string.filters), onOpenFilters, tile, selected = ui.saved.filter.isActive)
                ActionTile(Icons.Rounded.HelpOutline, stringResource(R.string.legend), onOpenLegend, tile)
            }
        }
        IconCircle(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.cd_collapse_summary), onClick = { vm.setSummaryCollapsed(true) },
            size = 32.dp, modifier = Modifier.align(Alignment.TopEnd))
    }
}

/**
 * The folded summary: an icon for what it summarises, the same title and subtitle as the full header, and a chevron.
 * The whole bar opens the summary again; dragging the sheet up still opens the tabs.
 */
@Composable
private fun MiniSummary(ui: MapUiState, onRestore: () -> Unit) {
    val c = NexusTheme.colors
    val icon = when {
        ui.saved.filter.isActive -> Icons.Rounded.Tune
        ui.plan.isNotEmpty() -> Icons.Rounded.Route
        else -> Icons.Rounded.Explore
    }
    Row(
        Modifier.fillMaxWidth().height(SheetHeaderHeightMini).clip(NexusShapes.cardSmall).nexusClickable(pressedScale = 0.98f, onClick = onRestore),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.signalSoft), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.signal, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(summaryTitle(ui), style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(summarySubtitle(ui), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        IconCircle(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.cd_expand_summary), onClick = onRestore, size = 32.dp)
    }
}
