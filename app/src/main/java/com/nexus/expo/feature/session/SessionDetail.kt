package com.nexus.expo.feature.session

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Place
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import com.nexus.expo.designsystem.component.Avatar
import com.nexus.expo.designsystem.component.SuccessBurst
import com.nexus.expo.designsystem.component.GroupScope
import com.nexus.expo.designsystem.component.GroupedList
import com.nexus.expo.designsystem.component.ListRow
import com.nexus.expo.designsystem.component.ProgressLine
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.ui.hhmm
import com.nexus.expo.ui.aboveSharedElements
import com.nexus.expo.ui.followHero
import com.nexus.expo.ui.sharedContainer
import androidx.compose.foundation.shape.RoundedCornerShape
import com.nexus.expo.ui.rememberDayParts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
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
    val level = ui.venue.levels.firstOrNull { it.id == room?.levelId }
    val day = ui.venue.days.firstOrNull { it.index == s.day }
    val ended = s.day < ui.nowDay || (s.day == ui.nowDay && s.endMin <= ui.nowMinute)
    val live = s.day == ui.nowDay && ui.nowMinute in s.startMin until s.endMin
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Hero(s, zone?.name.orEmpty(), zc, live, scroll.value)
            // key facts card overlapping the hero (Shazam "concert guide" / Apple Maps place card pattern)
            Column(
                Modifier.aboveSharedElements().followHero(90).padding(horizontal = 16.dp).offset(y = (-28).dp)
                    .nexusShadow(Elevation.Medium, NexusShapes.card).clip(NexusShapes.card).background(c.surface),
            ) {
                val dayParts = day?.let { rememberDayParts(it) }
                val whenSub = when {
                    live -> stringResource(R.string.agenda_min_left, s.endMin - ui.nowMinute)
                    ended -> stringResource(R.string.status_ended)
                    s.day == ui.nowDay && s.startMin - ui.nowMinute <= 120 -> stringResource(R.string.agenda_in_min, s.startMin - ui.nowMinute)
                    else -> stringResource(R.string.agenda_duration, s.durationMin)
                }
                ListRow(
                    title = listOfNotNull(dayParts?.let { "${it.weekday} ${it.dayOfMonth} ${it.month}" }, "${hhmm(s.startMin)} – ${hhmm(s.endMin)}").joinToString(" · "),
                    subtitle = whenSub, icon = Icons.Rounded.CalendarMonth, iconTint = c.signal, iconBackground = c.signalSoft, trailing = null,
                )
                GroupScope.Divider()
                ListRow(
                    title = listOfNotNull(room?.name, room?.code?.let { "($it)" }).joinToString(" "),
                    subtitle = listOfNotNull(level?.name, zone?.name).joinToString(" · "),
                    icon = Icons.Rounded.Place, iconTint = zc, iconBackground = zc.copy(alpha = 0.14f),
                    onClick = { vm.showOnMap(); onShowOnMap() },
                    trailing = { Icon(Icons.Rounded.Map, stringResource(R.string.show_on_map), tint = c.signal, modifier = Modifier.size(22.dp)) },
                )
                GroupScope.Divider(inset = 16.dp)
                SeatsMeter(ui.taken, ui.capacity, zc)
            }
            Column(Modifier.followHero(170).padding(horizontal = 20.dp).offset(y = (-12).dp)) {
                AnimatedVisibility(ui.clashes.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 16.dp).clip(NexusShapes.cardSmall).background(c.danger.copy(alpha = 0.1f)).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Warning, null, tint = c.danger, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.clash_with, ui.clashes.firstOrNull()?.title.orEmpty()), style = NexusTheme.type.label, color = c.danger)
                    }
                }
                SectionHeader(stringResource(R.string.about), large = true)
                Spacer(Modifier.height(8.dp))
                Text(s.description, style = NexusTheme.type.body, color = c.inkSoft)
                if (s.tags.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.tags.forEach { t ->
                            Text("#$t", style = NexusTheme.type.caption, color = c.inkSoft,
                                modifier = Modifier.clip(NexusShapes.pill).background(c.surfaceMuted).padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                }
                val speakers = s.speakerIds.mapNotNull { ui.venue.speakerById[it] }
                if (speakers.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    SectionHeader(stringResource(R.string.speakers), large = true)
                    Spacer(Modifier.height(10.dp))
                    GroupedList {
                        speakers.forEachIndexed { i, sp ->
                            if (i > 0) Divider(inset = 76.dp)
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.Top) {
                                Avatar(sp.name, hexColor(sp.avatarColor), size = 46.dp)
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(sp.name, style = NexusTheme.type.titleSmall, color = c.ink)
                                    Text("${sp.title} · ${sp.company}", style = NexusTheme.type.caption, color = c.signal)
                                    Spacer(Modifier.height(6.dp))
                                    Text(sp.bio, style = NexusTheme.type.caption, color = c.inkSoft)
                                }
                            }
                        }
                    }
                }
                val more = ui.venue.sessionsByObject[s.objectId].orEmpty().filter { it.day == s.day && it.id != s.id }.take(4)
                if (more.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    SectionHeader(stringResource(R.string.also_in_room, room?.name.orEmpty()), large = true)
                    Spacer(Modifier.height(10.dp))
                    GroupedList {
                        more.forEachIndexed { i, o ->
                            if (i > 0) Divider(inset = 16.dp)
                            Row(
                                Modifier.fillMaxWidth().nexusClickable(pressedScale = 0.98f) { onOpenSession(o.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.width(56.dp)) {
                                    Text(hhmm(o.startMin), style = NexusTheme.type.code, color = c.ink)
                                    Text(stringResource(R.string.agenda_duration, o.durationMin), style = NexusTheme.type.caption, color = c.inkFaint)
                                }
                                Text(o.title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.inkFaint)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(130.dp))
            }
        }
        // floating top bar: glass buttons over the hero, solid once the hero has scrolled away
        val solid = scroll.value > 220
        com.nexus.expo.ui.StatusBarOverDarkContent(!solid)
        val barBg by animateColorAsState(if (solid) c.surface else Color.Transparent, tween(NexusMotion.MEDIUM), label = "barBg")
        Row(
            Modifier.aboveSharedElements(2f).fillMaxWidth().background(barBg).windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(
                Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack, size = 40.dp,
                background = if (solid) c.surfaceMuted else Color.White.copy(alpha = 0.22f), tint = if (solid) c.ink else Color.White,
            )
            AnimatedVisibility(solid, Modifier.weight(1f).padding(horizontal = 12.dp), enter = fadeIn(), exit = fadeOut()) {
                Text(s.title, style = NexusTheme.type.titleSmall, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!solid) Spacer(Modifier.weight(1f))
            IconCircle(
                if (ui.planned) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, stringResource(R.string.add_to_plan),
                onClick = vm::togglePlan, size = 40.dp,
                background = when { ui.planned -> c.signal; solid -> c.surfaceMuted; else -> Color.White.copy(alpha = 0.22f) },
                tint = when { ui.planned -> c.onSignal; solid -> c.ink; else -> Color.White },
            )
        }
        // bottom action bar
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().nexusShadow(Elevation.High, androidx.compose.ui.graphics.RectangleShape).background(c.surface)) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(0.9f)) {
                    Text(hhmm(s.startMin) + " – " + hhmm(s.endMin), style = NexusTheme.type.titleSmall, color = c.ink)
                    Text(
                        when {
                            ui.registered == RegistrationStatus.REGISTERED -> stringResource(R.string.registered)
                            ui.registered == RegistrationStatus.WAITLISTED -> stringResource(R.string.waitlisted)
                            else -> stringResource(R.string.status_seats_left, (ui.capacity - ui.taken).coerceAtLeast(0))
                        },
                        style = NexusTheme.type.caption,
                        color = if (ui.registered == RegistrationStatus.REGISTERED) c.signal else c.inkSoft,
                    )
                }
                when {
                    ended -> NexusButton(stringResource(R.string.status_ended), {}, enabled = false, modifier = Modifier.weight(1.3f))
                    ui.registered != null -> NexusButton(
                        stringResource(if (ui.registered == RegistrationStatus.REGISTERED) R.string.cancel_registration else R.string.leave_waitlist),
                        vm::cancel, tone = ButtonTone.Secondary, modifier = Modifier.weight(1.3f))
                    ui.taken >= ui.capacity -> NexusButton(stringResource(R.string.join_waitlist), vm::register, tone = ButtonTone.Primary, modifier = Modifier.weight(1.3f))
                    else -> NexusButton(stringResource(R.string.register_free), vm::register, tone = ButtonTone.Signal, modifier = Modifier.weight(1.3f))
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
        // celebrate a new confirmed seat
        val lastStatus = remember { androidx.compose.runtime.mutableStateOf(ui.registered) }
        var celebrate by remember { androidx.compose.runtime.mutableIntStateOf(0) }
        LaunchedEffect(ui.registered) {
            if (lastStatus.value != RegistrationStatus.REGISTERED && ui.registered == RegistrationStatus.REGISTERED) celebrate++
            lastStatus.value = ui.registered
        }
        SuccessBurst(celebrate, Modifier.align(Alignment.Center))
    }
}

/** Zone-coloured hero with a soft parallax and concentric "ring" motif in the corner. */
@Composable
private fun Hero(s: Session, zoneName: String, zc: Color, live: Boolean, scrollY: Int) {
    val dark = lerp(zc, Color.Black, 0.38f)
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { translationY = scrollY * 0.35f }
            .sharedContainer("session-${s.id}", RoundedCornerShape(0.dp))
            .background(Brush.linearGradient(listOf(zc, dark)))
            .drawBehind {
                val center = Offset(size.width * 0.92f, size.height * 0.08f)
                for (i in 1..5) drawCircle(Color.White.copy(alpha = 0.07f), radius = size.width * 0.16f * i, center = center, style = Stroke(1.dp.toPx()))
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 20.dp, top = 64.dp, bottom = 52.dp),
    ) {
        Text("${kindName(s)} · $zoneName".uppercase(), style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(8.dp))
        Text(s.title, style = NexusTheme.type.headline, color = Color.White)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (live) StatusPill(stringResource(R.string.status_live), StatusTone.Live, solid = true)
            HeaderPill(s.level)
            HeaderPill(stringResource(if (s.language == "VI") R.string.lang_vi else R.string.lang_en))
            HeaderPill(stringResource(R.string.seats_capacity, s.capacity))
        }
    }
}

@Composable
private fun kindName(s: Session): String = com.nexus.expo.feature.agenda.kindLabel(s.kind)

@Composable
private fun SeatsMeter(taken: Int, capacity: Int, zc: Color) {
    val c = NexusTheme.colors
    val ratio = (taken.toFloat() / capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
    val tone = if (ratio >= 1f) c.danger else if (ratio > 0.85f) c.warning else c.success
    Column(Modifier.padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.seats_meter, taken, capacity), style = NexusTheme.type.label, color = c.ink, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.status_seats_left, (capacity - taken).coerceAtLeast(0)), style = NexusTheme.type.label, color = tone)
        }
        Spacer(Modifier.height(8.dp))
        ProgressLine(ratio, if (ratio > 0.85f) tone else zc, height = 6.dp)
    }
}

@Composable
private fun HeaderPill(text: String) {
    Text(
        text, style = NexusTheme.type.caption, color = Color.White, maxLines = 1,
        modifier = Modifier.clip(NexusShapes.pill).background(Color.White.copy(alpha = 0.2f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
