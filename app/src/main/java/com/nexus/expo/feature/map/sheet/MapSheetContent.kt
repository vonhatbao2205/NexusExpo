package com.nexus.expo.feature.map.sheet

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.CodeTag
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SegmentedTabs
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.feature.map.SheetTab
import com.nexus.expo.model.venue.ObjectKind

/**
 * Content of the map's expandable bottom sheet.
 * * Collapsed (peek): a one-glance summary — the selected object (code, name, status, primary action)
 *   or, without a selection, the visit plan summary / active-filter result count.
 * * Expanded: tabs Explore (results / what's on), Details (selected object), Plan (visit list).
 */
@Composable
fun MapSheetContent(
    ui: MapUiState,
    viewModel: MapViewModel,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpenSession: (String) -> Unit,
    compact: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.padding(horizontal = 20.dp).height(if (compact) 72.dp else 118.dp)) {
            val sel = ui.selected
            if (sel != null) SelectedHeader(ui, viewModel, onExpand, compact) else SummaryHeader(ui, onExpand, compact)
        }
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
            transitionSpec = { fadeIn() togetherWith fadeOut() },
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

@Composable
private fun SelectedHeader(ui: MapUiState, vm: MapViewModel, onExpand: () -> Unit, compact: Boolean) {
    val c = NexusTheme.colors
    val o = ui.selected ?: return
    val zone = ui.venue.zoneById[o.zoneId]
    val facts = ui.facts[o.id]
    val ex = o.exhibitorId?.let { ui.venue.exhibitorById[it] }
    val zc = zone?.let { hexColor(it.color) } ?: c.ink
    if (compact) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onExpand).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CodeTag(o.code, zc)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ex?.name ?: o.name, style = NexusTheme.type.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (facts != null) StatusChip(o.kind, facts)
            }
            val inPlan = ui.plan.any { it.item.itemId == o.id }
            if (o.kind != ObjectKind.SERVICE) {
                NexusButton(stringResource(if (inPlan) R.string.in_plan else R.string.add_to_plan), { vm.togglePlan(o.id) },
                    tone = if (inPlan) ButtonTone.Secondary else ButtonTone.Primary, compact = true)
            }
            Spacer(Modifier.width(8.dp))
            IconCircle(Icons.Rounded.Close, stringResource(R.string.cd_deselect), onClick = vm::clearSelection, size = 32.dp)
        }
        return
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onExpand)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CodeTag(o.code, zc)
            Spacer(Modifier.width(8.dp))
            Text(
                listOfNotNull(zone?.shortName, ui.venue.levels.firstOrNull { it.id == o.levelId }?.shortName).joinToString(" · "),
                style = NexusTheme.type.caption, color = c.inkSoft, modifier = Modifier.weight(1f), maxLines = 1,
            )
            IconCircle(Icons.Rounded.Close, stringResource(R.string.cd_deselect), onClick = vm::clearSelection, size = 32.dp)
        }
        Spacer(Modifier.height(6.dp))
        Text(ex?.name ?: o.name, style = NexusTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (facts != null) StatusChip(o.kind, facts)
            if (facts?.matches == false) StatusPill(stringResource(R.string.hidden_by_filter), com.nexus.expo.designsystem.component.StatusTone.Neutral)
            Spacer(Modifier.weight(1f))
            val inPlan = facts?.planOrder != null && ui.plan.any { it.item.itemId == o.id }
            if (o.kind != ObjectKind.SERVICE) {
                NexusButton(
                    text = stringResource(if (inPlan) R.string.in_plan else R.string.add_to_plan),
                    onClick = { vm.togglePlan(o.id) },
                    tone = if (inPlan) ButtonTone.Secondary else ButtonTone.Primary,
                    icon = if (inPlan) Icons.Rounded.Check else Icons.Rounded.AddLocationAlt,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun SummaryHeader(ui: MapUiState, onExpand: () -> Unit, compact: Boolean) {
    val c = NexusTheme.colors
    Column(Modifier.fillMaxWidth().clickable(onClick = onExpand)) {
        if (!compact) {
            Text(stringResource(R.string.sheet_overline, ui.dayLabel, ui.clockLabel).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint)
            Spacer(Modifier.height(6.dp))
        }
        val title = when {
            ui.saved.filter.isActive -> stringResource(R.string.results_title, ui.resultIds.size)
            ui.plan.isNotEmpty() -> stringResource(R.string.plan_summary_title, ui.plan.size)
            else -> stringResource(R.string.welcome_title)
        }
        Text(title, style = NexusTheme.type.title, color = c.ink, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(c.signalSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.TouchApp, null, tint = c.signal, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.width(8.dp))
            val sub = when {
                ui.saved.filter.isActive -> stringResource(R.string.results_hint)
                ui.tour != null -> stringResource(R.string.plan_summary_sub, ui.tour.totalWalkMin.toInt().coerceAtLeast(1), ui.tour.totalLengthM.toInt())
                else -> stringResource(R.string.gesture_hint)
            }
            Text(sub, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 2)
        }
    }
}
