package com.nexus.expo.feature.map.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WrongLocation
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
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.feature.map.PlanEntry

/** The visit plan = the multi-selection list. Removing a row here updates the pins on the canvas immediately. */
@Composable
fun PlanTab(ui: MapUiState, vm: MapViewModel) {
    val c = NexusTheme.colors
    if (ui.plan.isEmpty()) {
        EmptyState(Icons.Rounded.Route, stringResource(R.string.plan_empty_title), stringResource(R.string.plan_empty_body))
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surfaceMuted).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.plan_stops, ui.plan.size), style = NexusTheme.type.titleSmall, color = c.ink)
                        val tour = ui.tour
                        Text(
                            if (tour != null) stringResource(R.string.plan_walk, tour.totalWalkMin.toInt().coerceAtLeast(1), tour.totalLengthM.toInt())
                            else stringResource(R.string.plan_walk_unknown),
                            style = NexusTheme.type.caption, color = c.inkSoft,
                        )
                    }
                    NexusButton(
                        stringResource(if (ui.saved.showRoute) R.string.hide_route else R.string.show_route),
                        { vm.setShowRoute(!ui.saved.showRoute) }, tone = ButtonTone.Secondary, compact = true,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexusButton(stringResource(R.string.optimize_route), vm::optimizePlan, icon = Icons.Rounded.AutoFixHigh, compact = true, tone = ButtonTone.Signal)
                    NexusButton(stringResource(R.string.clear_plan), vm::clearPlan, tone = ButtonTone.Ghost, compact = true)
                }
            }
        }
        if (ui.conflicts.isNotEmpty()) {
            item {
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.danger.copy(alpha = 0.1f)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = c.danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    val (a, b) = ui.conflicts.first()
                    Text(
                        stringResource(R.string.conflict_body, ui.venue.sessionById[a]?.title.orEmpty(), ui.venue.sessionById[b]?.title.orEmpty()),
                        style = NexusTheme.type.caption, color = c.danger,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
        itemsIndexed(ui.plan, key = { _, e -> e.item.itemId }) { i, entry ->
            if (i > 0 && entry.walkMinFromPrevious != null) WalkLeg(entry.walkMinFromPrevious)
            PlanRow(ui, entry, onClick = { entry.obj?.let { vm.focus(it.id) } }, onRemove = { vm.removePlanItem(entry.item.itemId) })
        }
    }
}

@Composable
private fun WalkLeg(minutes: Float) {
    val c = NexusTheme.colors
    Row(Modifier.padding(start = 13.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(2.dp).height(26.dp).background(c.line))
        Spacer(Modifier.width(20.dp))
        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = c.inkFaint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.walk_min, minutes.toInt().coerceAtLeast(1)), style = NexusTheme.type.caption, color = c.inkFaint)
    }
}

@Composable
private fun PlanRow(ui: MapUiState, e: PlanEntry, onClick: () -> Unit, onRemove: () -> Unit) {
    val c = NexusTheme.colors
    val zc = e.obj?.let { ui.venue.zoneById[it.zoneId] }?.let { hexColor(it.color) } ?: c.signal
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(c.signal), contentAlignment = Alignment.Center) {
            Text("${e.order}", style = NexusTheme.type.code, color = c.onSignal)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(zc))
                Text(e.subtitle, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            }
            val issue = e.issue
            when {
                issue?.startsWith("LATE_ARRIVAL") == true ->
                    StatusPill(stringResource(R.string.issue_late, issue.substringAfter(':')), StatusTone.Negative, Modifier.padding(top = 4.dp))
                issue?.startsWith("OTHER_DAY") == true ->
                    StatusPill(stringResource(R.string.issue_other_day, issue.substringAfter(':')), StatusTone.Neutral, Modifier.padding(top = 4.dp))
                issue?.startsWith("UNREACHABLE") == true ->
                    StatusPill(stringResource(R.string.issue_unreachable), StatusTone.Negative, Modifier.padding(top = 4.dp))
                e.arrivalMin != null ->
                    Text(stringResource(R.string.arrive_at, fmtMin(e.arrivalMin)), style = NexusTheme.type.caption, color = c.signal)
            }
        }
        if (e.obj == null) Icon(Icons.Rounded.WrongLocation, null, tint = c.inkFaint)
        IconCircle(Icons.Rounded.Close, stringResource(R.string.cd_remove_from_plan), onClick = onRemove, size = 32.dp)
    }
}
