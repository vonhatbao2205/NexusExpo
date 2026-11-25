package com.nexus.expo.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nexus.expo.R
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.core.MapFocusBus
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatCell
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.sheet.fmtMin
import com.nexus.expo.model.repository.PlanRepository
import com.nexus.expo.model.repository.RegistrationRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.model.user.RegistrationResult
import com.nexus.expo.model.user.RegistrationStatus
import com.nexus.expo.model.venue.Session
import com.nexus.expo.model.venue.Venue
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionDetailState(
    val venue: Venue, val session: Session, val registered: RegistrationStatus?, val planned: Boolean,
    val capacity: Int, val taken: Int, val clashes: List<Session>, val nowDay: Int, val nowMinute: Int,
)

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    handle: SavedStateHandle,
    venueRepository: VenueRepository,
    private val plan: PlanRepository,
    private val registrations: RegistrationRepository,
    private val focusBus: MapFocusBus,
    clock: ExpoClock,
) : ViewModel() {
    private val sessionId: String = checkNotNull(handle["sessionId"])
    private val venue = MutableStateFlow<Venue?>(null)
    private val messages = Channel<Int>(Channel.BUFFERED)
    val messageFlow = messages.receiveAsFlow()

    init { viewModelScope.launch { venue.value = venueRepository.venue() } }

    val state = combine(venue.filterNotNull(), registrations.registrations, registrations.live, plan.items, clock.time) { v, regs, live, items, time ->
        val s = v.sessionById[sessionId] ?: return@combine null
        val mine = (items.map { it.itemId } + regs.filterValues { it.status == RegistrationStatus.REGISTERED }.keys).toSet()
        val clashes = mine.mapNotNull { v.sessionById[it] }.filter { it.id != s.id && it.overlaps(s) }
        SessionDetailState(v, s, regs[s.id]?.status, items.any { it.itemId == s.id }, live[s.id]?.capacity ?: s.capacity,
            live[s.id]?.registered ?: s.registeredBase, clashes, time.day, time.minute)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun register() = viewModelScope.launch {
        when (val r = registrations.register(sessionId)) {
            is RegistrationResult.Registered -> { if (plan.items.value.none { it.itemId == sessionId }) plan.add(sessionId, PlanItemKind.SESSION); messages.send(R.string.msg_registered) }
            is RegistrationResult.Waitlisted -> messages.send(R.string.msg_waitlisted)
            is RegistrationResult.Failed -> messages.send(if (r.reason.name == "OFFLINE") R.string.msg_offline else R.string.msg_failed)
        }
    }
    fun cancel() = viewModelScope.launch { registrations.cancel(sessionId).onSuccess { messages.send(R.string.msg_registration_cancelled) } }
    fun togglePlan() = viewModelScope.launch {
        if (plan.items.value.any { it.itemId == sessionId }) plan.remove(sessionId) else plan.add(sessionId, PlanItemKind.SESSION)
    }
    fun showOnMap() { state.value?.session?.objectId?.let(focusBus::show) }
}

@Composable
fun SessionDetailScreen(
    sessionId: String,
    onBack: () -> Unit,
    onShowOnMap: () -> Unit,
    onOpenSession: (String) -> Unit,
    vm: SessionDetailViewModel = hiltViewModel(),
) {
    val st by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { vm.messageFlow.collect { snackbar.showSnackbar(ctx.getString(it)) } }
    val c = NexusTheme.colors
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    val s = ui.session
    val zone = ui.venue.zoneById[s.zoneId]
    val zc = zone?.let { hexColor(it.color) } ?: c.signal
    val room = ui.venue.objectById[s.objectId]
    val day = ui.venue.days.firstOrNull { it.index == s.day }
    val ended = s.day < ui.nowDay || (s.day == ui.nowDay && s.endMin <= ui.nowMinute)
    val live = s.day == ui.nowDay && ui.nowMinute in s.startMin until s.endMin
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(zc, zc.copy(alpha = 0.82f))))
                    .windowInsetsPadding(WindowInsets.statusBars).padding(20.dp),
            ) {
                IconCircle(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, background = Color.White.copy(alpha = 0.22f), tint = Color.White)
                Spacer(Modifier.height(22.dp))
                Text("${s.kind.name} · ${zone?.name.orEmpty()}".uppercase(), style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(6.dp))
                Text(s.title, style = NexusTheme.type.headline, color = Color.White)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderPill(s.level)
                    HeaderPill(if (s.language == "VI") "Tiếng Việt" else "English")
                    HeaderPill("${s.capacity} seats")
                    if (live) StatusPill(stringResource(R.string.status_live), StatusTone.Live, solid = true)
                }
            }
            Column(Modifier.padding(20.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    StatCell(stringResource(R.string.stat_when), "${day?.label.orEmpty()} · ${fmtMin(s.startMin)}–${fmtMin(s.endMin)}", Modifier.weight(1.4f))
                    StatCell(stringResource(R.string.stat_where), "${room?.name.orEmpty()} · ${ui.venue.levels.firstOrNull { it.id == room?.levelId }?.shortName.orEmpty()}", Modifier.weight(1f))
                }
                Spacer(Modifier.height(16.dp))
                val ratio = (ui.taken.toFloat() / ui.capacity).coerceIn(0f, 1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.seats_meter, ui.taken, ui.capacity), style = NexusTheme.type.label, color = c.ink, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.status_seats_left, (ui.capacity - ui.taken).coerceAtLeast(0)), style = NexusTheme.type.label,
                        color = if (ratio >= 1f) c.danger else if (ratio > 0.85f) c.warning else c.success)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                    color = if (ratio >= 1f) c.danger else if (ratio > 0.85f) c.warning else zc, trackColor = c.surfaceMuted, drawStopIndicator = {})
                if (ui.clashes.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.danger.copy(alpha = 0.1f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, null, tint = c.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.clash_with, ui.clashes.first().title), style = NexusTheme.type.caption, color = c.danger)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(s.description, style = NexusTheme.type.body, color = c.inkSoft)
                if (s.speakerIds.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(stringResource(R.string.speakers))
                    s.speakerIds.mapNotNull { ui.venue.speakerById[it] }.forEach { sp ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(hexColor(sp.avatarColor)), contentAlignment = Alignment.Center) {
                                Text(sp.name.split(' ').mapNotNull { it.firstOrNull() }.take(2).joinToString(""), style = NexusTheme.type.titleSmall, color = Color.White)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(sp.name, style = NexusTheme.type.bodyStrong, color = c.ink)
                                Text("${sp.title} · ${sp.company}", style = NexusTheme.type.caption, color = c.inkSoft)
                                Spacer(Modifier.height(4.dp))
                                Text(sp.bio, style = NexusTheme.type.caption, color = c.inkFaint)
                            }
                        }
                    }
                }
                if (s.tags.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(s.tags.joinToString("  ") { "#$it" }, style = NexusTheme.type.label, color = c.signal)
                }
                val more = ui.venue.sessionsByObject[s.objectId].orEmpty().filter { it.day == s.day && it.id != s.id }.take(4)
                if (more.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(stringResource(R.string.also_in_room, room?.name.orEmpty()))
                    more.forEach { o ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpenSession(o.id) }.padding(vertical = 8.dp)) {
                            Text(fmtMin(o.startMin), style = NexusTheme.type.code, color = c.ink, modifier = Modifier.width(56.dp))
                            Text(o.title, style = NexusTheme.type.body, color = c.ink, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(120.dp))
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(c.surfaceRaised).navigationBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(Icons.Rounded.Map, stringResource(R.string.show_on_map), onClick = { vm.showOnMap(); onShowOnMap() }, size = 48.dp)
            IconCircle(if (ui.planned) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd, stringResource(R.string.add_to_plan),
                onClick = vm::togglePlan, size = 48.dp, background = if (ui.planned) c.signal else c.surfaceMuted, tint = if (ui.planned) c.onSignal else c.ink)
            when {
                ended -> NexusButton(stringResource(R.string.status_ended), {}, enabled = false, modifier = Modifier.weight(1f))
                ui.registered != null -> NexusButton(
                    stringResource(if (ui.registered == RegistrationStatus.REGISTERED) R.string.cancel_registration else R.string.leave_waitlist),
                    vm::cancel, tone = ButtonTone.Secondary, modifier = Modifier.weight(1f))
                ui.taken >= ui.capacity -> NexusButton(stringResource(R.string.join_waitlist), vm::register, modifier = Modifier.weight(1f))
                else -> NexusButton(stringResource(R.string.register_free), vm::register, modifier = Modifier.weight(1f))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
    }
}

@Composable
private fun HeaderPill(text: String) {
    Text(
        text, style = NexusTheme.type.caption, color = Color.White,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
