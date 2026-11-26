package com.nexus.expo.feature.map.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.model.venue.ObjectKind

@Composable
fun ExploreTab(ui: MapUiState, vm: MapViewModel) {
    val venue = ui.venue
    if (ui.saved.filter.isActive) {
        if (ui.resultIds.isEmpty()) {
            EmptyState(
                Icons.Rounded.SearchOff, stringResource(R.string.no_results_title), stringResource(R.string.no_results_body),
                action = { NexusButton(stringResource(R.string.clear_filters), vm::clearFilter, compact = true) },
            )
            return
        }
        LazyColumn(contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.results_count, ui.resultIds.size), style = NexusTheme.type.label, color = NexusTheme.colors.inkSoft, modifier = Modifier.weight(1f))
                    NexusButton(stringResource(R.string.clear_filters), vm::clearFilter, tone = ButtonTone.Ghost, compact = true)
                }
            }
            items(ui.resultIds, key = { it }) { id ->
                val o = venue.objectById.getValue(id)
                ObjectRow(ui, o, onClick = { vm.focus(id) })
            }
        }
        return
    }
    val liveNow = ui.facts.entries.mapNotNull { (id, f) -> f.live?.let { id to it } }.sortedBy { it.second.startMin }
    val upNext = venue.sessions.filter { s ->
        val f = ui.facts[s.objectId]
        f?.next?.id == s.id && f.live == null
    }.sortedBy { it.startMin }.take(6)
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item { SectionHeader(stringResource(R.string.happening_now), Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) }
        if (liveNow.isEmpty()) {
            item { Text(stringResource(R.string.nothing_live), style = NexusTheme.type.caption, color = NexusTheme.colors.inkSoft, modifier = Modifier.padding(horizontal = 20.dp)) }
        }
        items(liveNow, key = { "live-" + it.first }) { (objId, s) ->
            SessionLine(s.title, venue.objectById[objId]?.name.orEmpty(), fmtMin(s.startMin), fmtMin(s.endMin), live = true) { vm.focus(objId) }
        }
        if (upNext.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.up_next), Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)) }
            items(upNext, key = { "next-" + it.id }) { s ->
                SessionLine(s.title, venue.objectById[s.objectId]?.name.orEmpty(), fmtMin(s.startMin), fmtMin(s.endMin), live = false) { vm.focus(s.objectId) }
            }
        }
        item { SectionHeader(stringResource(R.string.districts), Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp)) }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(venue.zones.filter { it.id != "CORE" }, key = { it.id }) { z ->
                    val zc = hexColor(z.color)
                    val count = venue.objects.count { it.zoneId == z.id && (it.kind == ObjectKind.BOOTH || it.kind == ObjectKind.PAVILION) }
                    Column(
                        Modifier
                            .width(232.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(listOf(zc, zc.copy(alpha = 0.78f))))
                            .clickable { vm.toggleZone(z.id) }
                            .padding(16.dp),
                    ) {
                        Text(z.shortName.uppercase(), style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.8f))
                        Spacer(Modifier.height(4.dp))
                        Text(z.name, style = NexusTheme.type.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(z.tagline, style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.9f), maxLines = 2, minLines = 2)
                        Spacer(Modifier.height(10.dp))
                        z.inspiredBy.firstOrNull()?.let { insp ->
                            Text(
                                stringResource(R.string.inspired_by, insp.event, insp.city), style = NexusTheme.type.caption,
                                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.exhibitors_count, count), style = NexusTheme.type.label, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionLine(title: String, place: String, start: String, end: String, live: Boolean, onClick: () -> Unit) {
    val c = NexusTheme.colors
    Row(
        Modifier.fillMaxWidth().nexusClickable(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(54.dp)) {
            Text(start, style = NexusTheme.type.code, color = if (live) c.live else c.ink, maxLines = 1)
            Text(end, style = NexusTheme.type.caption, color = c.inkFaint, maxLines = 1)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(place, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1)
        }
        if (live) StatusPill(stringResource(R.string.status_live), StatusTone.Live)
    }
}
