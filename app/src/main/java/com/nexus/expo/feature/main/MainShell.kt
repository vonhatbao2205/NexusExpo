package com.nexus.expo.feature.main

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.Hairline
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.agenda.AgendaScreen
import com.nexus.expo.feature.exhibitors.ExhibitorsScreen
import com.nexus.expo.feature.map.MapScreen
import com.nexus.expo.feature.profile.ProfileScreen

private data class Tab(val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(R.string.nav_explore, Icons.Rounded.Explore),
    Tab(R.string.nav_agenda, Icons.Rounded.CalendarMonth),
    Tab(R.string.nav_exhibitors, Icons.Rounded.Storefront),
    Tab(R.string.nav_you, Icons.Rounded.Person),
)

/** Bottom-navigation shell. The map keeps its state while other tabs are shown. */
@Composable
fun MainShell(
    onOpenSession: (String) -> Unit,
    onOpenImmersive: (Int, String?) -> Unit,
    onOpenBadge: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditProfile: () -> Unit,
    onSignIn: () -> Unit,
    vm: MainShellViewModel = hiltViewModel(),
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Session reminders need the notification permission (Android 13+); ask once when the shell opens.
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    // "Show on map" from any screen switches back to the Explore tab.
    val revision by vm.revision.collectAsStateWithLifecycle()
    var handled by rememberSaveable { androidx.compose.runtime.mutableLongStateOf(revision) }
    LaunchedEffect(revision) { if (revision != handled) { tab = 0; handled = revision } }
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    val content: @Composable (Modifier) -> Unit = { mod ->
        Box(mod) {
            // The map stays composed (keeps camera + sheet) and is simply covered by other tabs.
            MapScreen(onOpenImmersive = onOpenImmersive, onOpenSession = onOpenSession, insideShell = true)
            AnimatedContent(targetState = tab, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { t ->
                when (t) {
                    1 -> AgendaScreen(onOpenSession = onOpenSession)
                    2 -> ExhibitorsScreen(onShowOnMap = vm::showOnMap)
                    3 -> ProfileScreen(onOpenBadge = onOpenBadge, onOpenSettings = onOpenSettings, onEditProfile = onEditProfile,
                        onOpenSession = onOpenSession, onSignIn = onSignIn, onShowOnMap = vm::showOnMap)
                    else -> Box(Modifier.fillMaxSize())
                }
            }
        }
    }
    if (landscape) {
        Row(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            NavRail(tab) { tab = it }
            content(Modifier.weight(1f))
        }
    } else {
        Column(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            content(Modifier.weight(1f))
            BottomBar(tab) { tab = it }
        }
    }
}

/** Landscape navigation: a vertical rail keeps the full height for the map. */
@Composable
private fun NavRail(selected: Int, onSelect: (Int) -> Unit) {
    val c = NexusTheme.colors
    Column(
        Modifier.fillMaxHeight().width(84.dp).background(c.surfaceRaised)
            .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.systemBars.only(
                androidx.compose.foundation.layout.WindowInsetsSides.Vertical + androidx.compose.foundation.layout.WindowInsetsSides.Start))
            .padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        tabs.forEachIndexed { i, t ->
            val on = i == selected
            Column(
                Modifier.clip(NexusShapes.card).semantics { this.selected = on }.clickable(role = Role.Tab) { onSelect(i) }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.clip(NexusShapes.pill).background(if (on) c.ink else c.surfaceRaised).padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Icon(t.icon, null, tint = if (on) c.background else c.inkSoft, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(3.dp))
                Text(stringResource(t.label), style = NexusTheme.type.caption, color = if (on) c.ink else c.inkSoft)
            }
        }
    }
}

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val c = NexusTheme.colors
    Column(Modifier.fillMaxWidth().background(c.surfaceRaised).navigationBarsPadding()) {
        Hairline()
        Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(NexusShapes.card)
                        .semantics { this.selected = on }
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.clip(NexusShapes.pill).background(if (on) c.ink else c.surfaceRaised).padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Icon(t.icon, null, tint = if (on) c.background else c.inkSoft, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(stringResource(t.label), style = NexusTheme.type.caption, color = if (on) c.ink else c.inkSoft)
                }
            }
        }
    }
}
