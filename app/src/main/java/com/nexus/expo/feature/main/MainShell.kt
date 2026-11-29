package com.nexus.expo.feature.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.window.core.layout.WindowSizeClass
import com.nexus.expo.designsystem.theme.Elevation
import com.nexus.expo.designsystem.theme.FloatingTabBarHeight
import com.nexus.expo.designsystem.theme.LocalBottomChromeInset
import com.nexus.expo.designsystem.theme.LocalHazeState
import com.nexus.expo.designsystem.theme.LocalScreenEntrance
import com.nexus.expo.designsystem.theme.nexusGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.nexusClickable
import com.nexus.expo.feature.agenda.AgendaScreen
import com.nexus.expo.feature.exhibitors.ExhibitorsScreen
import com.nexus.expo.feature.map.MapScreen
import com.nexus.expo.feature.profile.ProfileScreen
import com.nexus.expo.ui.LocalTabReselects
import com.nexus.expo.ui.MainTab
import kotlinx.coroutines.flow.MutableSharedFlow

private data class Tab(val label: Int, val icon: ImageVector, val iconSelected: ImageVector)

private val tabs = listOf(
    Tab(R.string.nav_explore, Icons.Outlined.Explore, Icons.Rounded.Explore),
    Tab(R.string.nav_agenda, Icons.Outlined.CalendarMonth, Icons.Rounded.CalendarMonth),
    Tab(R.string.nav_exhibitors, Icons.Outlined.Storefront, Icons.Rounded.Storefront),
    Tab(R.string.nav_you, Icons.Outlined.Person, Icons.Rounded.Person),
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
    // Counts tab openings so the opened tab replays its entrance; saved, so rotation or a return from a detail screen
    // does not replay it.
    var entrance by rememberSaveable { mutableIntStateOf(0) }
    val openTab: (Int) -> Unit = { i -> if (i != tab) { tab = i; entrance++ } }
    // Tapping the tab that is already open scrolls that screen back to its top (Explore: re-frames the map).
    val reselects = remember { MutableSharedFlow<MainTab>(extraBufferCapacity = 1) }
    val selectTab: (Int) -> Unit = { i ->
        if (i == tab) {
            reselects.tryEmit(MainTab.entries[i])
        } else openTab(i)
    }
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
    LaunchedEffect(revision) { if (revision != handled) { openTab(0); handled = revision } }
    // Material 3 Adaptive: a navigation rail from the medium width class up (tablets, foldables, landscape phones),
    // otherwise the floating glass tab bar.
    val useRail = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val haze = rememberHazeState()
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val chromeInset = if (useRail) 0.dp else FloatingTabBarHeight + navInset + 20.dp
    val content: @Composable (Modifier) -> Unit = { mod ->
        Box(mod.hazeSource(haze)) {
            // The map stays composed (keeps camera + sheet) and is simply covered by other tabs.
            MapScreen(onOpenImmersive = onOpenImmersive, onOpenSession = onOpenSession, insideShell = true, visible = tab == 0)
            AnimatedContent(
                targetState = tab,
                transitionSpec = { NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut },
                label = "tab",
            ) { t ->
                when (MainTab.entries[t]) {
                    MainTab.Agenda -> AgendaScreen(onOpenSession = onOpenSession)
                    MainTab.Exhibitors -> ExhibitorsScreen(onShowOnMap = vm::showOnMap)
                    MainTab.You -> ProfileScreen(onOpenBadge = onOpenBadge, onOpenSettings = onOpenSettings, onEditProfile = onEditProfile,
                        onOpenSession = onOpenSession, onSignIn = onSignIn, onShowOnMap = vm::showOnMap)
                    MainTab.Explore -> Box(Modifier.fillMaxSize())
                }
            }
        }
    }
    CompositionLocalProvider(
        LocalHazeState provides haze, LocalBottomChromeInset provides chromeInset, LocalTabReselects provides reselects,
        LocalScreenEntrance provides entrance,
    ) {
        if (useRail) {
            Row(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
                NavRail(tab, selectTab)
                content(Modifier.weight(1f))
            }
        } else {
            Box(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
                content(Modifier.fillMaxSize())
                FloatingTabBar(
                    tab, selectTab,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
                )
            }
        }
    }
}

/** Landscape navigation: a vertical rail keeps the full height for the map. */
@Composable
private fun NavRail(selected: Int, onSelect: (Int) -> Unit) {
    val c = NexusTheme.colors
    Row(Modifier.fillMaxHeight()) {
        Column(
            Modifier.fillMaxHeight().width(84.dp).background(c.surface)
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEachIndexed { i, t -> TabItem(t, i == selected, showIndicator = true) { onSelect(i) } }
        }
        Box(Modifier.fillMaxHeight().width(1.dp).background(c.line))
    }
}

/**
 * Floating glass tab bar (Haze 2.1 Glass over whatever scrolls behind it). One indicator pill slides between tabs on
 * a spring, icons switch from outlined to filled, and the active label gains weight.
 */
@Composable
private fun FloatingTabBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = NexusTheme.colors
    BoxWithConstraints(
        modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .height(FloatingTabBarHeight)
            .nexusGlass(LocalHazeState.current, NexusShapes.pill, Elevation.High)
            .padding(horizontal = 6.dp),
    ) {
        val slot = maxWidth / tabs.size
        val indicatorW = slot - 8.dp
        val x by animateDpAsState(slot * selected + 4.dp, NexusMotion.layoutSpring(), label = "navIndicator")
        Box(
            Modifier.offset(x = x).align(Alignment.CenterStart).size(indicatorW, FloatingTabBarHeight - 14.dp)
                .clip(NexusShapes.pill).background(c.signal.copy(alpha = if (c.isDark) 0.22f else 0.12f)),
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            tabs.forEachIndexed { i, t ->
                TabItem(t, i == selected, showIndicator = false, compact = true, modifier = Modifier.weight(1f)) { onSelect(i) }
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, on: Boolean, showIndicator: Boolean, modifier: Modifier = Modifier, compact: Boolean = false, onClick: () -> Unit) {
    val c = NexusTheme.colors
    val fg by animateColorAsState(if (on) c.signal else c.inkSoft, tween(NexusMotion.MEDIUM), label = "tabFg")
    val label by animateColorAsState(if (on) c.ink else c.inkSoft, tween(NexusMotion.MEDIUM), label = "tabLabel")
    val pill by animateColorAsState(if (on && showIndicator) c.signalSoft else c.surface.copy(alpha = 0f), tween(NexusMotion.MEDIUM), label = "tabPill")
    Column(
        modifier
            .semantics { this.selected = on }
            .clip(NexusShapes.cardSmall)
            .nexusClickable(role = Role.Tab, pressedScale = 0.9f, haptic = !on, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(if (compact) 44.dp else 60.dp, if (compact) 26.dp else 32.dp).clip(NexusShapes.pill).background(pill), contentAlignment = Alignment.Center) {
            AnimatedContent(on, transitionSpec = { NexusMotion.fadeThroughIn togetherWith NexusMotion.fadeThroughOut }, label = "tabIcon") { sel ->
                Icon(if (sel) tab.iconSelected else tab.icon, null, tint = fg, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(tab.label),
            style = if (on) NexusTheme.type.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else NexusTheme.type.caption,
            color = label, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
