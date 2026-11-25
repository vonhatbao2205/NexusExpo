package com.nexus.expo.feature.agenda

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.sheet.fmtMin
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.SessionKind

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AgendaScreen(onOpenSession: (String) -> Unit, vm: AgendaViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ui = state ?: return Box(Modifier.fillMaxSize().background(NexusTheme.colors.background))
    val c = NexusTheme.colors
    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.agenda_overline).uppercase(), style = NexusTheme.type.overline, color = c.inkFaint)
                Text(stringResource(R.string.agenda_title), style = NexusTheme.type.headline, color = c.ink)
            }
            FilterChip(stringResource(R.string.my_agenda), ui.filter.mineOnly, { vm.setMineOnly(!ui.filter.mineOnly) }, icon = Icons.Rounded.BookmarkAdded)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.venue.days.forEach { d ->
                val on = d.index == ui.day
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(if (on) c.ink else c.surface)
                        .clickable { vm.setDay(d.index) }.padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(d.label.substringBefore(' ').uppercase(), style = NexusTheme.type.overline, color = if (on) c.background.copy(alpha = 0.7f) else c.inkFaint)
                    Text(d.label.substringAfter(' '), style = NexusTheme.type.titleSmall, color = if (on) c.background else c.ink)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(44.dp).clip(NexusShapes.pill).background(c.surface).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.inkSoft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                if (ui.filter.query.isEmpty()) Text(stringResource(R.string.agenda_search_hint), style = NexusTheme.type.body, color = c.inkFaint)
                BasicTextField(ui.filter.query, vm::setQuery, singleLine = true, textStyle = NexusTheme.type.body.copy(color = c.ink),
                    cursorBrush = SolidColor(c.signal), modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(SessionKind.KEYNOTE, SessionKind.TALK, SessionKind.PANEL, SessionKind.WORKSHOP, SessionKind.DEMO, SessionKind.SHOW)) { k ->
                FilterChip(kindLabel(k), k in ui.filter.kinds, { vm.toggleKind(k) })
            }
            items(ui.venue.zones.filter { it.id != "LAUNCHPAD" }, key = { it.id }) { z ->
                FilterChip(z.shortName, z.id in ui.filter.tracks, { vm.toggleTrack(z.id) }, dot = hexColor(z.color))
            }
        }
        Spacer(Modifier.height(6.dp))
        if (ui.groups.isEmpty()) {
            EmptyState(Icons.Rounded.EventBusy, stringResource(R.string.agenda_empty_title), stringResource(R.string.agenda_empty_body),
                action = { NexusButton(stringResource(R.string.clear_filters), vm::clear, compact = true) })
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            ui.groups.forEach { (start, sessions) ->
                stickyHeader(key = "h$start") {
                    val nowGroup = ui.day == ui.nowDay && sessions.any { ui.nowMinute in it.startMin until it.endMin }
                    Row(Modifier.fillMaxWidth().background(c.background).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtMin(start), style = NexusTheme.type.number, color = if (nowGroup) c.live else c.ink)
                        Spacer(Modifier.width(10.dp))
                        if (nowGroup) StatusPill(stringResource(R.string.status_live_now), StatusTone.Live)
                    }
                }
                items(sessions, key = { it.id }) { s -> SessionCard(ui, s, onClick = { onOpenSession(s.id) }, onPlan = { vm.togglePlan(s.id) }) }
            }
        }
    }
}

@Composable
private fun kindLabel(k: SessionKind) = stringResource(when (k) {
    SessionKind.KEYNOTE -> R.string.kind_keynote; SessionKind.TALK -> R.string.kind_talk; SessionKind.PANEL -> R.string.kind_panel
    SessionKind.WORKSHOP -> R.string.kind_workshop; SessionKind.DEMO -> R.string.kind_demo; SessionKind.SHOW -> R.string.kind_show
})

@Composable
private fun SessionCard(ui: AgendaUiState, s: Session, onClick: () -> Unit, onPlan: () -> Unit) {
    val c = NexusTheme.colors
    val zone = ui.venue.zoneById[s.zoneId]
    val zc = zone?.let { hexColor(it.color) } ?: c.ink
    val room = ui.venue.objectById[s.objectId]
    val reg = ui.registrations[s.id]
    val left = ui.seats[s.id]?.seatsLeft ?: (s.capacity - s.registeredBase)
    val live = ui.day == ui.nowDay && ui.nowMinute in s.startMin until s.endMin
    val ended = ui.day < ui.nowDay || (ui.day == ui.nowDay && s.endMin <= ui.nowMinute)
    val planned = s.id in ui.planned
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(20.dp)).background(c.surface).clickable(onClick = onClick),
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(zc))
        Column(Modifier.weight(1f).padding(14.dp)) {
            Text("${kindLabel(s.kind)} · ${zone?.shortName.orEmpty()} · ${s.level}" + if (s.language == "VI") " · VI" else "",
                style = NexusTheme.type.caption, color = c.inkFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(s.title, style = NexusTheme.type.titleSmall, color = if (ended) c.inkFaint else c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text("${fmtMin(s.startMin)}–${fmtMin(s.endMin)} · ${room?.name.orEmpty()} (${room?.code.orEmpty()})",
                style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    s.speakerIds.take(3).forEach { id ->
                        val sp = ui.venue.speakerById[id] ?: return@forEach
                        Box(Modifier.size(22.dp).clip(CircleShape).background(hexColor(sp.avatarColor)), contentAlignment = Alignment.Center) {
                            Text(sp.name.split(' ').mapNotNull { it.firstOrNull() }.take(2).joinToString(""), style = NexusTheme.type.caption.copy(fontSize = NexusTheme.type.caption.fontSize * 0.75f), color = c.onSignal)
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                when {
                    reg?.status == RegistrationStatus.REGISTERED -> StatusPill(stringResource(R.string.registered), StatusTone.Info, solid = true)
                    reg?.status == RegistrationStatus.WAITLISTED -> StatusPill(stringResource(R.string.waitlisted), StatusTone.Caution)
                    live -> StatusPill(stringResource(R.string.status_live), StatusTone.Live)
                    ended -> StatusPill(stringResource(R.string.status_ended), StatusTone.Neutral)
                    left <= 0 -> StatusPill(stringResource(R.string.status_full_waitlist), StatusTone.Negative)
                    left < s.capacity * 0.15 -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Caution)
                    else -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Positive)
                }
            }
        }
        Box(Modifier.padding(top = 12.dp, end = 12.dp)) {
            IconCircle(if (planned) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd, stringResource(R.string.add_to_plan),
                onClick = onPlan, background = if (planned) c.signal else c.surfaceMuted, tint = if (planned) c.onSignal else c.ink, size = 34.dp)
        }
    }
}
