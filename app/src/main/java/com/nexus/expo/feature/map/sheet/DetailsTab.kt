package com.nexus.expo.feature.map.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.Hairline
import com.nexus.expo.designsystem.component.Monogram
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatCell
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.MapUiState
import com.nexus.expo.feature.map.MapViewModel
import com.nexus.expo.feature.map.ObjectStatus
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.VenueObject

@Composable
fun DetailsTab(ui: MapUiState, vm: MapViewModel, onOpenSession: (String) -> Unit) {
    val o = ui.selected ?: return
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
        item { ActionRow(ui, o, vm) }
        when (o.kind) {
            ObjectKind.BOOTH, ObjectKind.PAVILION -> exhibitorDetails(ui, o)
            ObjectKind.HALL, ObjectKind.STAGE -> stageDetails(ui, o, vm, onOpenSession)
            ObjectKind.MEETING_ROOM -> item { RoomBooking(ui, o, vm) }
            ObjectKind.SERVICE -> item {
                Text(o.description, style = NexusTheme.type.body, color = NexusTheme.colors.inkSoft, modifier = Modifier.padding(top = 12.dp))
            }
        }
        val zone = ui.venue.zoneById[o.zoneId]
        if (zone != null && zone.inspiredBy.isNotEmpty() && o.kind != ObjectKind.SERVICE) {
            item { SectionHeader(stringResource(R.string.district_inspiration, zone.name), Modifier.padding(top = 22.dp, bottom = 8.dp)) }
            items(zone.inspiredBy) { insp ->
                Column(Modifier.padding(bottom = 10.dp)) {
                    Text("${insp.event} · ${insp.venue}, ${insp.city}", style = NexusTheme.type.label, color = NexusTheme.colors.ink)
                    Text(insp.borrowed, style = NexusTheme.type.caption, color = NexusTheme.colors.inkSoft)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(ui: MapUiState, o: VenueObject, vm: MapViewModel) {
    val context = LocalContext.current
    val facts = ui.facts[o.id]
    val inPlan = ui.plan.any { it.item.itemId == o.id }
    val fav = facts?.favorite == true
    val shareText = stringResource(R.string.share_text, o.name, o.code, ui.venue.name)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (o.kind != ObjectKind.SERVICE) {
            ActionTile(
                if (inPlan) Icons.Rounded.Check else Icons.Rounded.AddLocationAlt,
                stringResource(if (inPlan) R.string.in_plan else R.string.add_to_plan),
                highlighted = !inPlan, modifier = Modifier.weight(1f),
            ) { vm.togglePlan(o.id) }
            ActionTile(
                if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                stringResource(R.string.favorite), modifier = Modifier.weight(1f), tint = if (fav) Color(0xFFFF4F7B) else null,
            ) { vm.toggleFavorite(o.id) }
        }
        ActionTile(Icons.Rounded.Directions, stringResource(R.string.locate), modifier = Modifier.weight(1f)) { vm.focus(o.id, openDetails = true) }
        ActionTile(Icons.Rounded.Share, stringResource(R.string.share), modifier = Modifier.weight(1f)) {
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(android.content.Intent.createChooser(send, null))
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, modifier: Modifier = Modifier, highlighted: Boolean = false, tint: Color? = null, onClick: () -> Unit) {
    val c = NexusTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (highlighted) c.ink else c.surfaceMuted)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint ?: if (highlighted) c.background else c.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = NexusTheme.type.caption, color = if (highlighted) c.background else c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.exhibitorDetails(ui: MapUiState, o: VenueObject) {
    val ex = o.exhibitorId?.let { ui.venue.exhibitorById[it] } ?: return
    item {
        val c = NexusTheme.colors
        Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Monogram(ex.monogram, hexColor(ex.brandColor), size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(ex.tagline, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 2)
                Text("${ex.category} · ${flag(ex.country)} ${ex.country} · ${ex.website}", style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(14.dp))
        val facts = ui.facts[o.id]
        val demos = ex.demoSlots.filter { it.day == ui.day }
        Row(Modifier.fillMaxWidth()) {
            StatCell(stringResource(R.string.stat_status), when (facts?.status) {
                ObjectStatus.OPEN -> stringResource(R.string.status_open); ObjectStatus.LIMITED -> stringResource(R.string.status_busy)
                ObjectStatus.FULL -> stringResource(R.string.status_full); else -> stringResource(R.string.status_closed)
            }, Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_demos_today), "${demos.size}", Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_booth), "${o.code} · ${o.bounds.width.toInt()}×${o.bounds.height.toInt()} m", Modifier.weight(1.3f))
        }
        Spacer(Modifier.height(14.dp))
        Hairline()
        Spacer(Modifier.height(14.dp))
        Text(ex.description, style = NexusTheme.type.body, color = c.inkSoft)
        Spacer(Modifier.height(14.dp))
        SectionHeader(stringResource(R.string.products))
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ex.products.forEach { p ->
                Text(p, style = NexusTheme.type.label, color = c.ink,
                    modifier = Modifier.clip(NexusShapes.chip).background(c.surfaceMuted).padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }
        if (demos.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SectionHeader(stringResource(R.string.demos_today))
            demos.forEach { d ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtMin(d.startMin), style = NexusTheme.type.code, color = c.ink, modifier = Modifier.width(52.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.demo_meta, d.durationMin, d.booked, d.capacity), style = NexusTheme.type.caption, color = c.inkSoft)
                    }
                    val past = d.startMin + d.durationMin <= ui.minute
                    when {
                        past -> StatusPill(stringResource(R.string.status_ended), StatusTone.Neutral)
                        d.booked >= d.capacity -> StatusPill(stringResource(R.string.status_full), StatusTone.Negative)
                        else -> StatusPill(stringResource(R.string.status_seats_left, d.capacity - d.booked), StatusTone.Positive)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.stageDetails(ui: MapUiState, o: VenueObject, vm: MapViewModel, onOpenSession: (String) -> Unit) {
    val today = ui.venue.sessionsByObject[o.id].orEmpty().filter { it.day == ui.day }
    item {
        val facts = ui.facts[o.id]
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            StatCell(stringResource(R.string.stat_capacity), "${o.capacity}", Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_now), facts?.live?.let { fmtMin(it.startMin) + "–" + fmtMin(it.endMin) } ?: "—", Modifier.weight(1f),
                valueColor = if (facts?.live != null) NexusTheme.colors.live else NexusTheme.colors.ink)
            StatCell(stringResource(R.string.stat_next), facts?.next?.let { fmtMin(it.startMin) } ?: "—", Modifier.weight(1f))
        }
        if (o.description.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(o.description, style = NexusTheme.type.body, color = NexusTheme.colors.inkSoft)
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.sessions_today, today.size))
    }
    items(today, key = { it.id }) { s -> SessionRow(ui, s, vm, onOpenSession) }
}

@Composable
fun SessionRow(ui: MapUiState, s: Session, vm: MapViewModel, onOpenSession: (String) -> Unit) {
    val c = NexusTheme.colors
    val reg = ui.registrations[s.id]
    val live = ui.seats[s.id]
    val left = live?.seatsLeft ?: (s.capacity - s.registeredBase).coerceAtLeast(0)
    val ended = s.endMin <= ui.minute
    val now = ui.minute in s.startMin until s.endMin
    val inPlan = ui.plan.any { it.item.itemId == s.id }
    val conflict = ui.conflicts.any { it.first == s.id || it.second == s.id }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenSession(s.id) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.width(56.dp)) {
            Text(fmtMin(s.startMin), style = NexusTheme.type.code, color = if (now) c.live else c.ink)
            Text(fmtMin(s.endMin), style = NexusTheme.type.caption, color = c.inkFaint)
        }
        Column(Modifier.weight(1f)) {
            Text(s.kind.name.lowercase().replaceFirstChar { it.uppercase() } + " · " + s.level, style = NexusTheme.type.caption, color = c.inkFaint)
            Text(s.title, style = NexusTheme.type.bodyStrong, color = if (ended) c.inkFaint else c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    reg?.status == RegistrationStatus.REGISTERED -> StatusPill(stringResource(R.string.registered), StatusTone.Info, solid = true)
                    reg?.status == RegistrationStatus.WAITLISTED -> StatusPill(stringResource(R.string.waitlisted), StatusTone.Caution)
                    ended -> StatusPill(stringResource(R.string.status_ended), StatusTone.Neutral)
                    now -> StatusPill(stringResource(R.string.status_live), StatusTone.Live)
                    left == 0 -> StatusPill(stringResource(R.string.status_full_waitlist), StatusTone.Negative)
                    left < s.capacity * 0.15 -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Caution)
                    else -> StatusPill(stringResource(R.string.status_seats_left, left), StatusTone.Positive)
                }
                if (conflict) StatusPill(stringResource(R.string.time_conflict), StatusTone.Negative)
                if (inPlan && reg == null) StatusPill(stringResource(R.string.in_plan), StatusTone.Info)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (!ended) {
            if (reg != null) NexusButton(stringResource(R.string.cancel), { vm.cancelRegistration(s.id) }, tone = ButtonTone.Secondary, compact = true)
            else NexusButton(stringResource(if (left == 0) R.string.join_waitlist else R.string.register), { vm.register(s.id) }, tone = ButtonTone.Primary, compact = true)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomBooking(ui: MapUiState, o: VenueObject, vm: MapViewModel) {
    val c = NexusTheme.colors
    val busy = ui.busy[o.id].orEmpty().filter { it.day == ui.day }
    val mine = ui.myBookings.filter { it.roomId == o.id && it.day == ui.day }
    var selectedStart by rememberSaveable(o.id) { mutableStateOf<Int?>(null) }
    var duration by rememberSaveable(o.id) { mutableIntStateOf(30) }
    Column(Modifier.padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            StatCell(stringResource(R.string.stat_capacity), stringResource(R.string.people, o.capacity), Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_now), stringResource(if (ui.facts[o.id]?.status == ObjectStatus.FULL) R.string.status_occupied else R.string.status_free), Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_free_slots), "${(18 * 60 - 9 * 60) / 30 - busy.sumOf { (it.endMin - it.startMin) / 30 }}", Modifier.weight(1f))
        }
        if (o.description.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(o.description + if (o.tags.isNotEmpty()) " · " + o.tags.joinToString(" · ") else "", style = NexusTheme.type.caption, color = c.inkSoft)
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader(stringResource(R.string.book_a_slot, ui.dayLabel))
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            var t = 9 * 60
            while (t < 18 * 60) {
                val start = t
                val isMine = mine.any { start in it.startMin until it.endMin }
                val isBusy = !isMine && busy.any { start in it.startMin until it.endMin }
                val past = start + 30 <= ui.minute
                val picked = selectedStart != null && start >= selectedStart!! && start < selectedStart!! + duration
                val bg = when { isMine -> c.signal; picked -> c.ink; isBusy || past -> c.surfaceMuted; else -> c.surface }
                val fg = when { isMine || picked -> Color.White; isBusy || past -> c.inkFaint; else -> c.ink }
                Box(
                    Modifier
                        .width(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .border(1.dp, if (isBusy || past || isMine || picked) Color.Transparent else c.line, RoundedCornerShape(10.dp))
                        .clickable(enabled = !isBusy && !past && !isMine) { selectedStart = if (selectedStart == start) null else start }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(fmtMin(start), style = NexusTheme.type.code, color = fg) }
                t += 30
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Legendlet(c.surface, stringResource(R.string.slot_free), border = true)
            Legendlet(c.surfaceMuted, stringResource(R.string.slot_taken))
            Legendlet(c.signal, stringResource(R.string.slot_mine))
        }
        if (selectedStart != null) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90).forEach { d ->
                    com.nexus.expo.designsystem.component.FilterChip("$d′", duration == d, { duration = d })
                }
                Spacer(Modifier.weight(1f))
                NexusButton(
                    stringResource(R.string.book_range, fmtMin(selectedStart!!), fmtMin(selectedStart!! + duration)),
                    { vm.bookRoom(o.id, ui.day, selectedStart!!, selectedStart!! + duration); selectedStart = null },
                    compact = true,
                )
            }
        }
        if (mine.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionHeader(stringResource(R.string.my_bookings))
            mine.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmtMin(b.startMin)}–${fmtMin(b.endMin)}", style = NexusTheme.type.code, color = c.ink, modifier = Modifier.weight(1f))
                    NexusButton(stringResource(R.string.cancel), { vm.cancelBooking(b.id) }, tone = ButtonTone.Secondary, compact = true)
                }
            }
        }
    }
}

@Composable
private fun Legendlet(color: Color, label: String, border: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(color)
            .then(if (border) Modifier.border(1.dp, NexusTheme.colors.line, RoundedCornerShape(4.dp)) else Modifier))
        Spacer(Modifier.width(4.dp))
        Text(label, style = NexusTheme.type.caption, color = NexusTheme.colors.inkSoft)
    }
}

private fun flag(cc: String): String = if (cc.length != 2) "" else
    String(Character.toChars(0x1F1E6 + (cc[0].uppercaseChar() - 'A'))) + String(Character.toChars(0x1F1E6 + (cc[1].uppercaseChar() - 'A')))
