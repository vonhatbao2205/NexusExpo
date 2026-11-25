package com.nexus.expo.feature.profile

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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.IconCircle
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.component.SectionHeader
import com.nexus.expo.designsystem.component.StatCell
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.sheet.fmtMin
import com.nexus.expo.model.user.AuthState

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
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.statusBars).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.signal, c.gold))), contentAlignment = Alignment.Center) {
                Text(name.split(' ').mapNotNull { it.firstOrNull() }.take(2).joinToString("").uppercase(), style = NexusTheme.type.title, color = Color.White)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = NexusTheme.type.title, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(profile?.email ?: stringResource(R.string.guest_sub), style = NexusTheme.type.caption, color = c.inkSoft, maxLines = 1)
            }
            IconCircle(Icons.Rounded.Settings, stringResource(R.string.settings), onClick = onOpenSettings)
        }
        Spacer(Modifier.height(18.dp))
        // Badge teaser (Ladder-style pass)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF151A2E), Color(0xFF3B4BFF), Color(0xFFC08A3E))))
                .clickable(onClick = onOpenBadge).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("NEXUS EXPO 2026", style = NexusTheme.type.overline, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.badge_title), style = NexusTheme.type.title, color = Color.White)
                Text(stringResource(R.string.badge_sub), style = NexusTheme.type.caption, color = Color.White.copy(alpha = 0.85f))
            }
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.QrCode2, null, tint = Color.Black, modifier = Modifier.size(40.dp))
            }
        }
        if (ui.auth !is AuthState.SignedIn) {
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.signalSoft).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CloudSync, null, tint = c.signal)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.guest_banner_title), style = NexusTheme.type.label, color = c.ink)
                    Text(stringResource(R.string.guest_banner_body), style = NexusTheme.type.caption, color = c.inkSoft)
                }
                NexusButton(stringResource(R.string.sign_in), onSignIn, compact = true, tone = ButtonTone.Signal)
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface).padding(16.dp)) {
            StatCell(stringResource(R.string.stat_plan), "${ui.planCount}", Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_registered), "${ui.registered.size}", Modifier.weight(1f))
            StatCell(stringResource(R.string.stat_bookings), "${ui.bookings.size}", Modifier.weight(1f))
            StatCell(stringResource(R.string.favorites), "${ui.favoriteCount}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(22.dp))
        SectionHeader(stringResource(R.string.my_sessions))
        Spacer(Modifier.height(6.dp))
        if (ui.registered.isEmpty() && ui.waitlisted.isEmpty()) {
            Text(stringResource(R.string.no_registrations), style = NexusTheme.type.caption, color = c.inkSoft)
        }
        (ui.registered + ui.waitlisted).forEach { s ->
            val waiting = s in ui.waitlisted
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenSession(s.id) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(36.dp).clip(CircleShape).background(ui.venue.zoneById[s.zoneId]?.let { hexColor(it.color) } ?: c.signal))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = NexusTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${ui.venue.days.firstOrNull { it.index == s.day }?.label.orEmpty()} · ${fmtMin(s.startMin)} · ${ui.venue.objectById[s.objectId]?.name.orEmpty()}" +
                        if (waiting) " · " + stringResource(R.string.waitlisted) else "", style = NexusTheme.type.caption, color = if (waiting) c.warning else c.inkSoft)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint)
            }
        }
        if (ui.bookings.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            SectionHeader(stringResource(R.string.my_bookings))
            ui.bookings.forEach { b ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { onShowOnMap(b.roomId) }) {
                        Text(ui.venue.objectById[b.roomId]?.name ?: b.roomId, style = NexusTheme.type.bodyStrong, color = c.ink)
                        Text("${ui.venue.days.firstOrNull { it.index == b.day }?.label.orEmpty()} · ${fmtMin(b.startMin)}–${fmtMin(b.endMin)}", style = NexusTheme.type.caption, color = c.inkSoft)
                    }
                    NexusButton(stringResource(R.string.cancel), { vm.cancelBooking(b.id) }, tone = ButtonTone.Secondary, compact = true)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        SectionHeader(stringResource(R.string.account))
        if (ui.auth is AuthState.SignedIn) {
            ProfileRow(Icons.Rounded.Edit, stringResource(R.string.edit_profile), onEditProfile)
            ProfileRow(Icons.AutoMirrored.Rounded.Logout, stringResource(R.string.sign_out), vm::signOut)
        } else {
            ProfileRow(Icons.AutoMirrored.Rounded.Logout, stringResource(R.string.sign_in_or_create), onSignIn)
        }
        ProfileRow(Icons.Rounded.Settings, stringResource(R.string.settings), onOpenSettings)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProfileRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val c = NexusTheme.colors
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = c.inkSoft, modifier = Modifier.size(20.dp))
        Text(label, style = NexusTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, null, tint = c.inkFaint)
    }
}
