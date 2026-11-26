package com.nexus.expo.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.GroupedList
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.ListRow
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatusPill
import com.nexus.expo.designsystem.component.StatusTone
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.LocalBottomChromeInset
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.designsystem.theme.hologram
import com.nexus.expo.designsystem.theme.nexusShadow
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.venue.ExpoDay
import com.nexus.expo.designsystem.theme.LocalReduceMotion
import com.nexus.expo.designsystem.theme.rememberStagger
import com.nexus.expo.designsystem.theme.staggered
import com.nexus.expo.ui.MainTab
import com.nexus.expo.ui.OnTabReselected
import com.nexus.expo.ui.hhmm
import com.nexus.expo.ui.sharedContainer
import com.nexus.expo.ui.rememberDayParts

@Composable
fun ProfileScreen(
    onOpenBadge: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenSession: (String) -> Unit,
    onSignIn: () -> Unit,
    onShowOnMap: (String) -> Unit,
    vm: ProfileViewModel = hiltViewModel(),
) {
    val st by vm.state.collectAsStateWithLifecycle()
    val c = NexusTheme.colors
    val ui = st ?: return Box(Modifier.fillMaxSize().background(c.background))
    val profile = (ui.auth as? AuthState.SignedIn)?.profile
    val name = profile?.displayName?.ifBlank { null } ?: stringResource(R.string.guest_name)
    val scroll = rememberScrollState()
    val stagger = rememberStagger("profile")
    val reduceMotion = LocalReduceMotion.current
    OnTabReselected(MainTab.You) {
        if (reduceMotion) scroll.scrollTo(0) else scroll.animateScrollTo(0)
    }
    Column(
        Modifier.fillMaxSize().background(c.background).verticalScroll(scroll)
            .windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(Modifier.staggered(stagger, 0), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(60.dp).clip(CircleShape).background(c.aurora).padding(2.5.dp).clip(CircleShape).background(c.background).padding(2.5.dp)
                .clip(CircleShape).background(c.aurora), contentAlignment = Alignment.Center) {
                Text(initials(name), style = NexusTheme.type.title, color = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = NexusTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(profile?.email ?: stringResource(R.string.guest_sub), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1)
            }
            IconCircle(Icons.Rounded.Settings, stringResource(R.string.settings), onClick = onOpenSettings, size = 40.dp,
                background = c.surface, modifier = Modifier.nexusShadow(Elevation.Low, CircleShape))
        }
        Spacer(Modifier.height(20.dp))
        PassCard(name, ui.venue.days, onOpenBadge, Modifier.staggered(stagger, 1))
        if (ui.auth !is AuthState.SignedIn) {
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.staggered(stagger, 2).fillMaxWidth().clip(NexusShapes.card).background(c.signalSoft).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.CloudSync, null, tint = c.signal)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.guest_banner_title), style = NexusTheme.type.label, color = c.ink)
                    Text(stringResource(R.string.guest_banner_body), style = NexusTheme.type.caption, color = c.inkSoft)
                }
                Spacer(Modifier.width(8.dp))
                NexusButton(stringResource(R.string.sign_in), onSignIn, compact = true, tone = ButtonTone.Signal)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.staggered(stagger, 3), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(Icons.Rounded.Bookmark, "${ui.planCount}", stringResource(R.string.stat_plan), c.signal, Modifier.weight(1f))
            StatTile(Icons.Rounded.EventAvailable, "${ui.registered.size}", stringResource(R.string.stat_registered), c.success, Modifier.weight(1f))
            StatTile(Icons.Rounded.MeetingRoom, "${ui.bookings.size}", stringResource(R.string.stat_bookings), c.gold, Modifier.weight(1f))
            StatTile(Icons.Rounded.Favorite, "${ui.favoriteCount}", stringResource(R.string.favorites), Color(0xFFFF4F7B), Modifier.weight(1f))
        }
        Spacer(Modifier.height(26.dp))
        SectionHeader(stringResource(R.string.my_sessions), large = true)
        Spacer(Modifier.height(10.dp))
        val mine = ui.registered + ui.waitlisted
        if (mine.isEmpty()) {
            Text(
                stringResource(R.string.no_registrations), style = NexusTheme.type.body, color = c.inkSoft,
                modifier = Modifier.fillMaxWidth().clip(NexusShapes.card).background(c.surface).padding(18.dp),
            )
        } else {
            GroupedList {
                mine.forEachIndexed { i, s ->
                    if (i > 0) Divider(inset = 76.dp)
                    val waiting = s in ui.waitlisted
                    val zc = ui.venue.zoneById[s.zoneId]?.let { hexColor(it.color) } ?: c.signal
                    Row(
                        Modifier.fillMaxWidth().nexusClickable(pressedScale = 0.98f) { onOpenSession(s.id) }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ui.venue.days.firstOrNull { it.index == s.day }?.let { DateBlock(it, zc) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${hhmm(s.startMin)} – ${hhmm(s.endMin)} · ${ui.venue.objectById[s.objectId]?.name.orEmpty()}",
                                style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (waiting) {
                                Spacer(Modifier.height(4.dp))
                                StatusPill(stringResource(R.string.waitlisted), StatusTone.Caution)
                            }
                        }
                    }
                }
            }
        }
        if (ui.bookings.isNotEmpty()) {
            Spacer(Modifier.height(26.dp))
            SectionHeader(stringResource(R.string.my_bookings), large = true)
            Spacer(Modifier.height(10.dp))
            GroupedList {
                ui.bookings.forEachIndexed { i, b ->
                    if (i > 0) Divider(inset = 76.dp)
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        ui.venue.days.firstOrNull { it.index == b.day }?.let { DateBlock(it, c.gold) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f).nexusClickable(pressedScale = 0.98f) { onShowOnMap(b.roomId) }) {
                            Text(ui.venue.objectById[b.roomId]?.name ?: b.roomId, style = NexusTheme.type.bodyStrong, color = c.ink)
                            Text("${hhmm(b.startMin)} – ${hhmm(b.endMin)}", style = NexusTheme.type.caption, color = c.inkSoft)
                        }
                        NexusButton(stringResource(R.string.cancel), { vm.cancelBooking(b.id) }, tone = ButtonTone.Danger, compact = true)
                    }
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        SectionHeader(stringResource(R.string.account), large = true)
        Spacer(Modifier.height(10.dp))
        GroupedList {
            if (ui.auth is AuthState.SignedIn) {
                ListRow(stringResource(R.string.edit_profile), icon = Icons.Rounded.Edit, iconTint = c.signal, iconBackground = c.signalSoft, onClick = onEditProfile)
                Divider()
            } else {
                ListRow(stringResource(R.string.sign_in_or_create), icon = Icons.AutoMirrored.Rounded.Login, iconTint = c.signal, iconBackground = c.signalSoft, onClick = onSignIn)
                Divider()
            }
            ListRow(stringResource(R.string.settings), icon = Icons.Rounded.Settings, iconTint = c.inkSoft, onClick = onOpenSettings)
            if (ui.auth is AuthState.SignedIn) {
                Divider()
                ListRow(stringResource(R.string.sign_out), icon = Icons.AutoMirrored.Rounded.Logout, iconTint = c.danger,
                    iconBackground = c.danger.copy(alpha = 0.1f), titleColor = c.danger, onClick = vm::signOut, trailing = null)
            }
        }
        Spacer(Modifier.height(28.dp + LocalBottomChromeInset.current))
    }
}

private fun initials(name: String) = name.split(' ').filter { it.isNotBlank() }.mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase()

/** Wallet-style pass teaser: brand gradient, ring motif, perforation and a QR tile. */
@Composable
private fun PassCard(name: String, days: List<ExpoDay>, onClick: () -> Unit, modifier: Modifier) {
    val c = NexusTheme.colors
    val holo = com.nexus.expo.ui.rememberHoloPhase()
    val first = days.firstOrNull()?.let { rememberDayParts(it) }
    val last = days.lastOrNull()?.let { rememberDayParts(it) }
    Row(
        modifier
            .fillMaxWidth()
            .sharedContainer("pass", RoundedCornerShape(26.dp))
            .nexusShadow(Elevation.High, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF111735), c.auroraStart, c.auroraMid)))
            .hologram(holo, strength = 0.55f, overContent = false)
            .drawBehind {
                val center = Offset(size.width * 0.15f, size.height * 1.1f)
                for (i in 1..6) drawCircle(Color.White.copy(alpha = 0.06f), radius = size.height * 0.32f * i, center = center, style = Stroke(1.dp.toPx()))
                val x = size.width - 104.dp.toPx()
                drawLine(Color.White.copy(alpha = 0.35f), Offset(x, 14.dp.toPx()), Offset(x, size.height - 14.dp.toPx()), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
            }
            .nexusClickable(pressedScale = 0.98f, haptic = true, onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("NEXUS EXPO 2026", style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.75f))
            Spacer(Modifier.height(6.dp))
            Text(name, style = NexusTheme.type.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.badge_title), style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.height(14.dp))
            if (first != null && last != null) {
                Text(
                    "${first.dayOfMonth}–${last.dayOfMonth} ${last.month} · Thu Thiem",
                    style = NexusTheme.type.label, color = Color.White,
                    modifier = Modifier.clip(NexusShapes.pill).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.width(36.dp))
        Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.QrCode2, stringResource(R.string.badge_sub), tint = Color(0xFF0D1220), modifier = Modifier.size(46.dp))
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, value: String, label: String, tint: Color, modifier: Modifier) {
    val c = NexusTheme.colors
    Column(
        modifier.nexusShadow(Elevation.Low, NexusShapes.cardSmall).clip(NexusShapes.cardSmall).background(c.surface)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(value, style = NexusTheme.type.number, color = c.ink)
        Text(label, style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Ticket-stub date block: weekday over a big day number, tinted by the session's zone. */
@Composable
private fun DateBlock(day: ExpoDay, tint: Color) {
    val parts = rememberDayParts(day)
    Column(
        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.12f)).border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(parts.weekday.uppercase(), style = NexusTheme.type.overline.copy(fontSize = NexusTheme.type.overline.fontSize * 0.9f), color = tint, maxLines = 1)
        Text("${parts.dayOfMonth}", style = NexusTheme.type.titleSmall.copy(fontFamily = NexusTheme.type.number.fontFamily), color = NexusTheme.colors.ink)
    }
}
