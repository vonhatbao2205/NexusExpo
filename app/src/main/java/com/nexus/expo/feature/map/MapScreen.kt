package com.nexus.expo.feature.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.FilterChip
import com.nexus.expo.designsystem.component.MapControlButton
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.render.MapCameraController
import com.nexus.expo.feature.map.render.MapLabels
import com.nexus.expo.feature.map.render.MapRenderModel
import com.nexus.expo.feature.map.render.PathPool
import com.nexus.expo.feature.map.render.ScenePaths
import com.nexus.expo.feature.map.render.VenueCanvas
import com.nexus.expo.feature.map.sheet.FilterSheet
import com.nexus.expo.feature.map.sheet.LegendSheet
import com.nexus.expo.feature.map.sheet.MapSheetContent
import com.nexus.expo.feature.map.sheet.TimeSheet
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.ProjectedScene
import com.nexus.expo.mapengine.Projection
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.mapengine.Viewport
import kotlin.math.roundToInt
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun MapScreen(
    onOpenImmersive: (levelId: Int, objectId: String?) -> Unit,
    onOpenSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    insideShell: Boolean = false,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ui = state
    if (ui == null) {
        Box(modifier.fillMaxSize().background(NexusTheme.colors.background))
        return
    }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val messages = rememberMessageTexts()
    val pendingFly = remember { mutableStateOf<String?>(null) }

    val venue = ui.venue
    val levelId = ui.saved.levelId
    val model = remember(venue, levelId) { SceneModel(venue, levelId) }
    val controller = remember(levelId) { MapCameraController(density.density) }

    val tilt by animateFloatAsState(if (ui.saved.viewMode == ViewMode.MODEL) 1f else 0f, tween(750), label = "tilt")
    val night by animateFloatAsState(if (ui.isNight) 1f else 0f, tween(1400), label = "night")
    val nightStep = (night * 6f).roundToInt() / 6f
    val selectedIndex = ui.saved.selectedId?.let { model.indexById[it] } ?: -1
    val lift by animateFloatAsState(if (selectedIndex >= 0) 1f else 0f, tween(320), label = "lift")

    val route = remember(ui.tour, ui.saved.showRoute, levelId) {
        if (!ui.saved.showRoute || ui.tour == null) emptyList()
        else ui.tour.legs.flatMap { leg ->
            val segs = ArrayList<List<com.nexus.expo.model.routing.RoutePoint>>()
            var cur = ArrayList<com.nexus.expo.model.routing.RoutePoint>()
            for (pt in leg.path.points) {
                if (pt.levelId == levelId) cur.add(pt) else if (cur.isNotEmpty()) { segs += cur; cur = ArrayList() }
            }
            if (cur.size > 1) segs += cur
            segs
        }
    }
    val render = remember(model, ui.facts, selectedIndex, ui.saved.filter, nightStep, route) {
        MapRenderModel(model, ui.facts, selectedIndex, ui.saved.filter.isActive, nightStep, route)
    }
    val scene = remember(model, tilt, render, lift) {
        ProjectedScene(
            model, Projection.blend(tilt, model.pivotX, model.pivotY),
            liftOf = { if (it == selectedIndex) 2.8f * lift else 0f },
            heightScaleOf = { render.heightFactor[it] },
        )
    }
    val pool = remember(levelId) { PathPool() }
    val routeScene = remember(scene, route) {
        route.map { seg ->
            FloatArray(seg.size * 2).also { arr ->
                seg.forEachIndexed { i, p ->
                    arr[i * 2] = scene.projection.sceneX(p.x, p.y)
                    arr[i * 2 + 1] = scene.projection.sceneY(p.x, p.y, 0.1f)
                }
            }
        }
    }
    val paths = remember(scene, routeScene) { ScenePaths(scene, pool, routeScene) }
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    // exhibitor logos for this level, decoded in the background at 96 px and drawn at the detail zoom level
    val logoStore = com.nexus.expo.ui.rememberLogoStore()
    val logos = remember(model) { androidx.compose.runtime.mutableStateMapOf<Int, androidx.compose.ui.graphics.ImageBitmap>() }
    LaunchedEffect(model) {
        model.objects.forEachIndexed { i, o ->
            val ex = o.exhibitorId ?: return@forEachIndexed
            logoStore.load(ex, maxPx = 96)?.let { logos[i] = it }
        }
    }
    val labels = remember(model, textMeasurer) { MapLabels(model, textMeasurer, density) }

    // keep the point at the centre of the screen still while the view tilts / rotates
    val lastProjection = remember(levelId) { mutableStateOf<Projection?>(null) }
    SideEffect {
        val prev = lastProjection.value
        val now = scene.projection
        if (prev != null && !prev.sameAs(now) && controller.initialized) {
            val c = controller.camera
            val vp = controller.viewport
            val world = FloatArray(2)
            prev.unprojectFloor(c.toSceneX(vp.visibleCenterX), c.toSceneY(vp.visibleCenterY), world)
            val sx = now.sceneX(world[0], world[1]); val sy = now.sceneY(world[0], world[1], 0f)
            controller.snapTo(Camera(c.scale, vp.visibleCenterX - sx * c.scale, vp.visibleCenterY - sy * c.scale))
        }
        lastProjection.value = now
    }

    // light status-bar icons over the night map, restored when leaving the screen or at daybreak
    val view = androidx.compose.ui.platform.LocalView.current
    val lightTheme = !NexusTheme.colors.isDark
    androidx.compose.runtime.DisposableEffect(night > 0.5f, lightTheme) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = lightTheme && night <= 0.5f
        onDispose { controller?.isAppearanceLightStatusBars = lightTheme }
    }

    val sheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded, skipHiddenState = true)
    val scaffold = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showLegend by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var topOverlayPx by remember { mutableStateOf(0f) }
    val navBarBottom = if (insideShell) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val landscapeCfg = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
    // In landscape the peek shows only the header; the tabs appear once the sheet is pulled up.
    val peek = (if (landscapeCfg) 104.dp else 190.dp) + navBarBottom
    val isLandscape = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp

    // camera persistence (rotation / process death)
    LaunchedEffect(controller) {
        snapshotFlow { controller.camera }.debounce(350).collect { c ->
            if (!controller.initialized) return@collect
            val vp = controller.viewport
            val world = FloatArray(2)
            scene.projection.unprojectFloor(c.toSceneX(vp.visibleCenterX), c.toSceneY(vp.visibleCenterY), world)
            viewModel.saveCamera(world[0], world[1], c.scale / density.density)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is MapEvent.ResetView -> controller.reset()
                is MapEvent.FlyTo -> pendingFly.value = e.objectId
                is MapEvent.Message -> {
                    if (e.text.startsWith("plan_")) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbar.showSnackbar(messages(e.text))
                }
            }
        }
    }
    val pendingFlyId = pendingFly.value
    LaunchedEffect(pendingFlyId, scene.model.levelId, controller.initialized) {
        val id = pendingFlyId ?: return@LaunchedEffect
        val idx = model.indexById[id] ?: return@LaunchedEffect
        if (!controller.initialized) return@LaunchedEffect
        val item = scene.objectItems[idx] ?: return@LaunchedEffect
        pendingFly.value = null
        // run in the screen's scope: clearing the request re-keys this effect, which must not cancel the flight
        scope.launch {
            if (sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand()
            controller.flyTo(item.anchorX, item.anchorY)
        }
    }

    BottomSheetScaffold(
        scaffoldState = scaffold,
        modifier = modifier,
        sheetPeekHeight = peek,
        sheetShape = NexusShapes.sheet,
        sheetContainerColor = NexusTheme.colors.surfaceRaised,
        sheetShadowElevation = 16.dp,
        sheetMaxWidth = if (isLandscape) 520.dp else 640.dp,
        sheetDragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 4.dp).clip(CircleShape).background(NexusTheme.colors.line))
        },
        snackbarHost = { SnackbarHost(snackbar) },
        sheetContent = {
            BoxWithConstraints {
                val maxSheet = LocalConfiguration.current.screenHeightDp.dp * (if (isLandscape) 0.86f else 0.72f)
                Box(Modifier.heightIn(max = maxSheet)) {
                    MapSheetContent(
                        ui = ui,
                        viewModel = viewModel,
                        compact = isLandscape,
                        expanded = sheetState.targetValue == SheetValue.Expanded,
                        onExpand = { scope.launch { sheetState.expand() } },
                        onOpenSession = onOpenSession,
                    )
                }
            }
        },
    ) { _ ->
        BoxWithConstraints(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val peekPx = with(density) { peek.toPx() }
            val sheetTop = runCatching { sheetState.requireOffset() }.getOrDefault(h - peekPx)
            // While collapsed the map is framed above the peek; when expanded, above the sheet.
            val bottomInset = if (sheetState.currentValue == SheetValue.Expanded) (h - sheetTop).coerceIn(peekPx, h * 0.75f) else peekPx
            // landscape: the map also fills the area behind the floating search bar
            val viewport = Viewport(w, h, insetTop = if (isLandscape) with(density) { 24.dp.toPx() } else topOverlayPx, insetBottom = bottomInset,
                insetRight = with(density) { 56.dp.toPx() }, insetLeft = with(density) { 8.dp.toPx() })
            SideEffect {
                controller.configure(scene.bounds, viewport) { content, vp ->
                    val cx = ui.saved.cameraCenterX; val cy = ui.saved.cameraCenterY; val dpm = ui.saved.cameraDpPerMetre
                    if (cx == null || cy == null || dpm == null) null
                    else Camera.centeredOn(scene.projection.sceneX(cx, cy), scene.projection.sceneY(cx, cy, 0f), dpm * density.density, vp)
                }
            }
            VenueCanvas(
                scene = scene, paths = paths, render = render, labels = labels, controller = controller, night = night,
                contentDescription = stringResource(R.string.map_cd, model.objects.size, model.level.name),
                logos = logos,
                onTap = { idx -> viewModel.onCanvasTap(idx?.let { model.objects[it].id }) },
                onLongPress = { idx -> viewModel.onCanvasLongPress(model.objects[idx].id) },
            )

            // ── top: search + filters ──
            Column(
                Modifier
                    .then(if (isLandscape) Modifier.widthIn(max = 560.dp) else Modifier.fillMaxWidth())
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 8.dp)
                    .onSizeChanged { topOverlayPx = it.height.toFloat() + with(density) { 12.dp.toPx() } },
            ) {
                SearchBar(
                    query = ui.saved.filter.query,
                    onQuery = viewModel::setQuery,
                    onSubmit = { if (ui.resultIds.isNotEmpty()) scope.launch { sheetState.expand() } },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                QuickFilters(ui, viewModel, onOpenFilters = { showFilters = true }, onOpenTime = { showTime = true })
            }

            // ── right: map controls ──
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .then(if (isLandscape) Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 8.dp, end = 12.dp)
                        else Modifier.padding(top = with(density) { topOverlayPx.toDp() }, end = 12.dp)),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 10.dp),
            ) {
                LevelSwitcher(venue.levels.map { it.id to it.shortName }, levelId, viewModel::setLevel)
                MapControlButton(
                    if (ui.saved.viewMode == ViewMode.MODEL) Icons.Rounded.Map else Icons.Rounded.Layers,
                    stringResource(R.string.cd_toggle_view),
                    onClick = { viewModel.setViewMode(if (ui.saved.viewMode == ViewMode.MODEL) ViewMode.PLAN else ViewMode.MODEL) },
                )
                MapControlButton(Icons.Rounded.ViewInAr, stringResource(R.string.cd_open_3d), onClick = { onOpenImmersive(levelId, ui.saved.selectedId) })
                MapControlButton(Icons.Rounded.HelpOutline, stringResource(R.string.cd_legend), onClick = { showLegend = true })
                MapControlButton(Icons.Rounded.CenterFocusStrong, stringResource(R.string.cd_reset_view), onClick = viewModel::resetView)
            }

            // ── empty result ──
            AnimatedVisibility(
                visible = ui.saved.filter.isActive && ui.resultIds.isEmpty(),
                enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.92f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                NoResultsCard(onClear = viewModel::clearFilter)
            }
        }
    }

    if (showFilters) FilterSheet(ui, viewModel, onDismiss = { showFilters = false })
    if (showLegend) LegendSheet(ui.venue, levelId, onDismiss = { showLegend = false })
    if (showTime) TimeSheet(ui, onPick = viewModel::setTime, onLive = viewModel::resumeLiveClock, onDismiss = { showTime = false })
}

@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onSubmit: () -> Unit, modifier: Modifier = Modifier) {
    val c = NexusTheme.colors
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .shadow(14.dp, NexusShapes.pill, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(NexusShapes.pill)
            .background(c.surface)
            .clickable { requester.requestFocus() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.inkSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(stringResource(R.string.search_hint), style = NexusTheme.type.body, color = c.inkFaint, maxLines = 1)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = NexusTheme.type.body.copy(color = c.ink),
                cursorBrush = SolidColor(c.signal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus(); onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(requester),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, stringResource(R.string.cd_clear_search), tint = c.inkSoft,
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onQuery(""); focus.clearFocus() }.padding(6.dp),
            )
        }
    }
}

@Composable
private fun QuickFilters(ui: MapUiState, vm: MapViewModel, onOpenFilters: () -> Unit, onOpenTime: () -> Unit) {
    val f = ui.saved.filter
    val zones = ui.venue.zones.filter { it.levelId == ui.saved.levelId && it.id != "CORE" }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                text = "${ui.dayLabel.substringBefore(' ')} · ${ui.clockLabel}",
                selected = false, onClick = onOpenTime, icon = Icons.Rounded.Schedule,
            )
        }
        item {
            FilterChip(
                text = stringResource(R.string.filters), selected = f.isActive, onClick = onOpenFilters, icon = Icons.Rounded.Tune,
                trailingCount = if (f.isActive) f.conditionCount else null,
            )
        }
        if (f.isActive) {
            item {
                FilterChip(text = stringResource(R.string.results_count, ui.resultIds.size) + " · " + stringResource(R.string.clear),
                    selected = false, onClick = vm::clearFilter, icon = Icons.Rounded.Close)
            }
        }
        item { FilterChip(stringResource(R.string.status_live_now), StatusFilter.LIVE_NOW in f.statuses, { vm.toggleStatus(StatusFilter.LIVE_NOW) }, dot = NexusTheme.colors.live) }
        item { FilterChip(stringResource(R.string.status_available), StatusFilter.AVAILABLE in f.statuses, { vm.toggleStatus(StatusFilter.AVAILABLE) }, dot = NexusTheme.colors.success) }
        items(zones, key = { it.id }) { z ->
            FilterChip(z.shortName, z.id in f.zones, { vm.toggleZone(z.id) }, dot = hexColor(z.color))
        }
    }
}

@Composable
private fun LevelSwitcher(levels: List<Pair<Int, String>>, current: Int, onSelect: (Int) -> Unit) {
    val c = NexusTheme.colors
    Column(
        Modifier
            .shadow(10.dp, NexusShapes.pill, ambientColor = Color.Black.copy(alpha = 0.18f))
            .clip(NexusShapes.pill)
            .background(c.surface)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        levels.sortedByDescending { it.first }.forEach { (id, short) ->
            val on = id == current
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(if (on) c.ink else Color.Transparent).clickable { onSelect(id) },
                contentAlignment = Alignment.Center,
            ) {
                Text(short, style = NexusTheme.type.code, color = if (on) c.background else c.inkSoft)
            }
        }
    }
}

@Composable
private fun NoResultsCard(onClear: () -> Unit) {
    val c = NexusTheme.colors
    Column(
        Modifier
            .padding(32.dp)
            .shadow(18.dp, NexusShapes.card)
            .clip(NexusShapes.card)
            .background(c.surface)
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.SearchOff, null, tint = c.inkSoft, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.no_results_title), style = NexusTheme.type.titleSmall, color = c.ink)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.no_results_body), style = NexusTheme.type.caption, color = c.inkSoft)
        Spacer(Modifier.height(14.dp))
        NexusButton(stringResource(R.string.clear_filters), onClear, tone = ButtonTone.Primary, compact = true)
    }
}

/** Maps view-model message keys to localized snackbar texts. */
@Composable
private fun rememberMessageTexts(): (String) -> String {
    val added = stringResource(R.string.msg_plan_added)
    val removed = stringResource(R.string.msg_plan_removed)
    val registered = stringResource(R.string.msg_registered)
    val waitlisted = stringResource(R.string.msg_waitlisted)
    val cancelled = stringResource(R.string.msg_registration_cancelled)
    val failed = stringResource(R.string.msg_failed)
    val offline = stringResource(R.string.msg_offline)
    val booked = stringResource(R.string.msg_room_booked)
    val taken = stringResource(R.string.msg_slot_taken)
    val optimized = stringResource(R.string.msg_route_optimized)
    return remember {
        { key: String ->
            when {
                key.startsWith("plan_added:") -> added.format(key.substringAfter(':'))
                key.startsWith("plan_removed:") -> removed.format(key.substringAfter(':'))
                key == "registered" -> registered
                key == "waitlisted" -> waitlisted
                key == "registration_cancelled" -> cancelled
                key == "room_booked" -> booked
                key == "route_optimized" -> optimized
                key.endsWith("OFFLINE") -> offline
                key.endsWith("SLOT_TAKEN") -> taken
                else -> failed
            }
        }
    }
}
