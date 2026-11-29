package com.nexus.expo.feature.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.HelpOutline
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.ui.MainTab
import com.nexus.expo.ui.OnTabReselected
import com.nexus.expo.designsystem.theme.LocalBottomChromeInset
import androidx.compose.material3.SheetState
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.window.core.layout.WindowSizeClass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.graphicsLayer
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusShapes
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.map.render.MapCameraController
import com.nexus.expo.feature.map.render.VenueCanvas
import com.nexus.expo.feature.map.sheet.FilterSheet
import com.nexus.expo.feature.map.sheet.LegendSheet
import com.nexus.expo.feature.map.sheet.MapSheetContent
import com.nexus.expo.feature.map.sheet.SheetHeaderHeight
import com.nexus.expo.feature.map.sheet.SheetHeaderHeightCompact
import com.nexus.expo.feature.map.sheet.SheetHeaderHeightMini
import com.nexus.expo.feature.map.sheet.sheetHeaderHeightCompactPlace
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.unit.Dp
import com.nexus.expo.designsystem.component.SuccessBurst
import androidx.compose.runtime.mutableIntStateOf
import com.nexus.expo.feature.map.sheet.TimeSheet
import com.nexus.expo.mapengine.Camera
import com.nexus.expo.mapengine.Projection
import com.nexus.expo.mapengine.Viewport
import kotlin.math.roundToInt
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch

/**
 * The Explore tab: the venue map with its floating chrome (search, quick filters, level and view controls)
 * and the place sheet. [visible] is false while another tab covers the map; the map then stops drawing and
 * animating but keeps its camera, sheet and level so switching back is instant.
 */
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun MapScreen(
    onOpenImmersive: (levelId: Int, objectId: String?) -> Unit,
    onOpenSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    insideShell: Boolean = false,
    visible: Boolean = true,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val ui = state
    if (ui == null) {
        Box(modifier.fillMaxSize().background(NexusTheme.colors.background))
        return
    }
    if (insideShell) OnTabReselected(MainTab.Explore) { viewModel.resetView() }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val messages = rememberMessageTexts()
    val pendingFly = remember { mutableStateOf<String?>(null) }
    val locate = remember { com.nexus.expo.feature.map.render.LocateRipple() }

    val venue = ui.venue
    val levelId = ui.saved.levelId
    // One camera for the whole screen: a level switch glides this camera, it never swaps it for another one.
    val controller = remember { MapCameraController(density.density, scope) }

    val tilt by animateFloatAsState(if (ui.saved.viewMode == ViewMode.MODEL) 1f else 0f, tween(750, easing = NexusMotion.Emphasized), label = "tilt")
    // The night plan from 18:30, and always with the dark theme so the map matches the chrome around it.
    val night by animateFloatAsState(if (ui.isNight || NexusTheme.colors.isDark) 1f else 0f, tween(1400), label = "night")
    val nightStep = (night * 6f).roundToInt() / 6f
    val lift by animateFloatAsState(if (ui.saved.selectedId != null) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 380f), label = "lift")
    val frame = rememberLevelFrame(ui, levelId, tilt, lift, nightStep)
    val scene = frame.scene
    val currentScene by rememberUpdatedState(scene)

    // Level switch: keep the previous level's frame for a short cross-fade + slide while the camera glides.
    val lastFrame = remember { arrayOfNulls<com.nexus.expo.feature.map.render.LevelFrame>(1) }
    val outgoingCandidate = remember(levelId) { lastFrame[0]?.takeIf { it.model.levelId != levelId } }
    SideEffect { lastFrame[0] = frame }
    val levelShift = remember(levelId) { Animatable(if (outgoingCandidate == null) 1f else 0f) }
    var transitionDone by remember(levelId) { mutableStateOf(outgoingCandidate == null) }
    LaunchedEffect(levelId) {
        levelShift.animateTo(1f, tween(LEVEL_SWITCH_MS, easing = NexusMotion.Emphasized))
        transitionDone = true
    }
    val outgoing = outgoingCandidate.takeUnless { transitionDone }
    val levelDirection = if (outgoingCandidate != null && outgoingCandidate.model.levelId > levelId) -1 else 1

    // keep the point at the centre of the screen still while the view tilts / rotates
    val lastProjection = remember { mutableStateOf<Projection?>(null) }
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
    val darkMap = visible && night > 0.5f
    androidx.compose.runtime.DisposableEffect(darkMap, lightTheme) {
        val window = (view.context as? android.app.Activity)?.window
        val insets = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        insets?.isAppearanceLightStatusBars = lightTheme && !darkMap
        onDispose { insets?.isAppearanceLightStatusBars = lightTheme }
    }

    // Header of the peek: the place card, the summary, or the summary folded into one line.
    val wide = currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
    val compactPlace = sheetHeaderHeightCompactPlace()
    fun headerFor(selected: Boolean, collapsed: Boolean) = when {
        !selected && collapsed -> SheetHeaderHeightMini
        wide && selected -> compactPlace
        wide -> SheetHeaderHeightCompact
        else -> SheetHeaderHeight
    }
    val headerTarget = headerFor(ui.selected != null, ui.saved.summaryCollapsed)
    val headerHeight = remember { Animatable(headerTarget, Dp.VectorConverter) }
    // A tap animates the header and the peek together. After a swipe the sheet is out of sight, so the new height
    // is applied in one step and the sheet then rises once to its new stop.
    val snapHeader = remember { booleanArrayOf(false) }
    // The header height sets the sheet's stops, so it waits while a finger is down or the swipe below holds it.
    var fingerDown by remember { mutableStateOf(false) }
    var holdHeader by remember { mutableStateOf(false) }
    LaunchedEffect(headerTarget) {
        snapshotFlow { !fingerDown && !holdHeader }.first { it }
        if (snapHeader[0]) {
            snapHeader[0] = false
            headerHeight.snapTo(headerTarget)
        } else headerHeight.animateTo(headerTarget, tween(NexusMotion.MEDIUM, easing = NexusMotion.Emphasized))
    }
    // Swiping the peek down (or TalkBack's "dismiss") makes it smaller: a place card closes, the summary folds into
    // its one-line bar. The sheet slides out, the smaller peek is set while it is out of sight, and it comes back up.
    // Its stops never change while a finger or a fling moves it (that would leave it stranded between stops).
    val canShrink = rememberUpdatedState(ui.selected != null || !ui.saved.summaryCollapsed)
    // the header content swaps without a transition while the sheet is out of sight
    val instantHeaderSwap = remember { booleanArrayOf(false) }
    val latestSaved = rememberUpdatedState(ui.saved)
    /** Closes the place card or folds the summary; returns the header height to expect and when the state has it. */
    val shrinkPeek = rememberUpdatedState {
        val selected = ui.selected != null
        val next = headerFor(false, if (selected) ui.saved.summaryCollapsed else true)
        snapHeader[0] = next != headerTarget
        instantHeaderSwap[0] = true
        if (selected) viewModel.clearSelection() else viewModel.setSummaryCollapsed(true)
        next to { s: MapSavedState -> s.selectedId == null && (selected || s.summaryCollapsed) }
    }
    // true from the moment the sheet is out of sight until it is back at its new stop
    val swapping = remember { booleanArrayOf(false) }
    val confirmSheetValue = remember { { v: SheetValue -> v != SheetValue.Hidden || canShrink.value || swapping[0] } }
    val sheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.PartiallyExpanded, confirmValueChange = confirmSheetValue, skipHiddenState = false,
    )
    // Height of the scaffold, where the hidden sheet's edge rests (written by the layout below).
    val layoutHeight = remember { floatArrayOf(Float.MAX_VALUE) }
    val hiddenSlopPx = with(density) { 8.dp.toPx() }
    LaunchedEffect(sheetState) {
        snapshotFlow {
            // out of sight: settled hidden, or a released sheet whose last few pixels of travel are not visible
            sheetState.currentValue == SheetValue.Hidden || sheetState.targetValue == SheetValue.Hidden && !fingerDown &&
                sheetTop(sheetState, 0f) >= layoutHeight[0] - hiddenSlopPx
        }.collectLatest { outOfSight ->
            if (!outOfSight) return@collectLatest
            holdHeader = true
            swapping[0] = true
            try {
                coroutineScope {
                    // the new state is computed while the sheet finishes sliding out
                    val (next, applied) = if (canShrink.value) shrinkPeek.value() else null to null
                    // Take the sheet from the fling: an animation towards a stop copes with the stops changing, a
                    // fling does not. This also skips the fling's last, invisible pixels.
                    val hiding = if (sheetState.currentValue != SheetValue.Hidden) launch {
                        try { sheetState.hide() } catch (e: CancellationException) { /* the rise below took over */ }
                    } else null
                    withFrameNanos { }
                    holdHeader = false
                    if (next != null && applied != null) {
                        // let the new header and its height reach the sheet first, so it rises in one movement
                        withTimeoutOrNull(600) {
                            snapshotFlow { latestSaved.value }.first(applied)
                            snapshotFlow { headerHeight.value }.first { it == next }
                        }
                        withFrameNanos { }
                    } else hiding?.join()
                    // a finger on the sheet outranks this animation; try again once it lets go
                    while (true) {
                        try {
                            sheetState.partialExpand()
                            break
                        } catch (e: CancellationException) {
                            currentCoroutineContext().ensureActive()
                            withFrameNanos { }
                        }
                    }
                }
            } finally {
                holdHeader = false
                swapping[0] = false
                instantHeaderSwap[0] = false
            }
        }
    }
    val scaffold = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showLegend by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    // Search starts folded into a small pill and opens on demand; the card only overlays the map while it is open.
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var focusSearch by remember { mutableStateOf(false) }
    BackHandler(enabled = searchOpen && visible) { searchOpen = false; focusSearch = false }
    // Measured bottom of the search area (pill or card), for the tools column in the narrow layout.
    var searchBottomPx by remember { mutableStateOf(0f) }
    val navBarBottom = if (insideShell) 0.dp else WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // the floating glass tab bar overlays the bottom of the tab content (0 in rail mode)
    val chromeInset = LocalBottomChromeInset.current
    // Drag handle + header. In the wide layout the header is short; the tabs appear once the sheet is pulled up.
    val peek = SHEET_HANDLE + headerHeight.value + chromeInset + navBarBottom
    val mapHaze = rememberHazeState()
    // Frosted while the map rests, solid while it moves: re-blurring a moving map every frame costs frames. The
    // state is read inside each chrome composable, so a pan only recomposes the chrome, never the sheet.
    val chromeHaze: () -> dev.chrisbanes.haze.HazeState? = { if (controller.moving) null else mapHaze }
    // collapsed position of the sheet's top edge, written by the layout below and read in the sheet's draw phase
    val collapsedTop = remember { floatArrayOf(Float.MAX_VALUE) }
    var celebrate by remember { mutableIntStateOf(0) }

    // camera persistence (rotation / process death), stored as world centre + dp per metre
    LaunchedEffect(controller) {
        snapshotFlow { controller.camera }.debounce(350).collect { c ->
            if (!controller.initialized) return@collect
            val vp = controller.viewport
            val world = FloatArray(2)
            currentScene.projection.unprojectFloor(c.toSceneX(vp.visibleCenterX), c.toSceneY(vp.visibleCenterY), world)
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
                    if (e.text == "room_booked" || e.text == "route_optimized") celebrate++
                    snackbar.showSnackbar(messages(e.text))
                }
            }
        }
    }
    // A fly-to waits until the camera frames the object's level (after the level glide has been started),
    // so a cross-level "Show on map" lands on the object instead of being overridden by the level overview.
    val pendingFlyId = pendingFly.value
    LaunchedEffect(pendingFlyId, controller.contentKey) {
        val id = pendingFlyId ?: return@LaunchedEffect
        if (controller.contentKey != levelId) return@LaunchedEffect
        val idx = frame.model.indexById[id] ?: return@LaunchedEffect
        val item = currentScene.objectItems[idx] ?: return@LaunchedEffect
        pendingFly.value = null
        if (sheetState.currentValue == SheetValue.Expanded) scope.launch { sheetState.partialExpand() }
        controller.flyTo(item.anchorX, item.anchorY) { scope.launch { locate.play(id) } }
    }

    Box(modifier.pointerInput(Unit) {
        // watches every touch on the screen without consuming it
        awaitPointerEventScope {
            while (true) fingerDown = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
        }
    }) {
    BottomSheetScaffold(
        scaffoldState = scaffold,
        sheetPeekHeight = peek,
        sheetShape = NexusShapes.sheet,
        sheetContainerColor = NexusTheme.colors.surfaceRaised,
        sheetShadowElevation = 16.dp,
        sheetMaxWidth = if (wide) 520.dp else 640.dp,
        sheetDragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 4.dp).clip(CircleShape).background(NexusTheme.colors.line))
        },
        sheetContent = {
            BoxWithConstraints {
                val maxSheet = LocalConfiguration.current.screenHeightDp.dp * (if (wide) 0.86f else 0.74f)
                Box(Modifier.heightIn(max = maxSheet).padding(bottom = chromeInset)) {
                    MapSheetContent(
                        ui = ui,
                        viewModel = viewModel,
                        compact = wide,
                        headerHeight = headerHeight.value,
                        instantHeaderSwap = { instantHeaderSwap[0] },
                        expanded = sheetState.targetValue == SheetValue.Expanded,
                        onExpand = { scope.launch { sheetState.expand() } },
                        onOpenSession = onOpenSession,
                        onOpenFilters = { showFilters = true },
                        onOpenLegend = { showLegend = true },
                        // the tabs fade in over the first 12 % of screen height the sheet is pulled up, and stay
                        // hidden while the header changes height so they never flash under a shrinking header
                        contentAlpha = {
                            val collapsed = collapsedTop[0]
                            if (headerHeight.isRunning) 0f
                            else ((collapsed - sheetTop(sheetState, collapsed)) / (collapsed * 0.12f + 1f)).coerceIn(0f, 1f)
                        },
                    )
                }
            }
        },
    ) { _ ->
        BoxWithConstraints(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val peekPx = with(density) { peek.toPx() }
            val statusBarPx = if (wide) 0f else WindowInsets.statusBars.getTop(density).toFloat()
            SideEffect { collapsedTop[0] = h - peekPx; layoutHeight[0] = h }
            // While collapsed the map is framed above the peek; when expanded, above the sheet. Derived so a
            // drag of the sheet does not recompose the map on every frame.
            val bottomInset by remember(h, peekPx) {
                derivedStateOf {
                    if (sheetState.currentValue != SheetValue.Expanded) peekPx
                    else (h - runCatching { sheetState.requireOffset() }.getOrDefault(h - peekPx)).coerceIn(peekPx, h * 0.75f)
                }
            }
            // The map is framed below the folded search pill and stays put while the card opens over it (wide: the map
            // also fills the area behind the search).
            val pillBottomPx = statusBarPx + with(density) { (SearchPillHeight + 20.dp).toPx() }
            val viewport = Viewport(w, h, insetTop = if (wide) with(density) { 24.dp.toPx() } else pillBottomPx, insetBottom = bottomInset,
                insetRight = with(density) { 60.dp.toPx() }, insetLeft = with(density) { 8.dp.toPx() })
            SideEffect {
                controller.configure(levelId, scene.bounds, viewport) {
                    val cx = ui.saved.cameraCenterX; val cy = ui.saved.cameraCenterY; val dpm = ui.saved.cameraDpPerMetre
                    if (cx == null || cy == null || dpm == null) null
                    else Camera.centeredOn(scene.projection.sceneX(cx, cy), scene.projection.sceneY(cx, cy, 0f), dpm * density.density, viewport)
                }
            }
            VenueCanvas(
                frame = frame, outgoing = outgoing, levelShift = levelShift.asState(), levelDirection = levelDirection,
                controller = controller, night = night, visible = visible, locate = locate,
                contentDescription = stringResource(R.string.map_cd, frame.model.objects.size, frame.model.level.name),
                onTap = { idx -> viewModel.onCanvasTap(idx?.let { frame.model.objects[it].id }) },
                onLongPress = { idx -> viewModel.onCanvasLongPress(frame.model.objects[idx].id) },
                modifier = Modifier.hazeSource(mapHaze),
            )

            // ── top: the search pill, opening into one glass card with search and quick filters ──
            AnimatedContent(
                targetState = searchOpen,
                transitionSpec = {
                    (fadeIn(tween(NexusMotion.MEDIUM)) togetherWith fadeOut(tween(NexusMotion.SHORT)))
                        .using(SizeTransform(clip = false) { _, _ -> NexusMotion.layoutSpring() })
                },
                contentAlignment = Alignment.TopStart,
                label = "search",
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 12.dp, end = if (wide) 72.dp else 12.dp, top = 8.dp)
                    .then(if (wide) Modifier.widthIn(max = 520.dp) else Modifier)
                    .onSizeChanged { searchBottomPx = it.height.toFloat() + with(density) { 20.dp.toPx() } + statusBarPx },
            ) { open ->
                if (open) {
                    SearchCard(
                        ui = ui, vm = viewModel, haze = chromeHaze,
                        onSubmit = { if (ui.resultIds.isNotEmpty()) scope.launch { sheetState.expand() } },
                        onOpenFilters = { showFilters = true }, onOpenTime = { showTime = true },
                        onCollapse = { searchOpen = false; focusSearch = false },
                        autoFocus = focusSearch,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    SearchPill(
                        ui = ui, haze = chromeHaze,
                        onExpand = { focusSearch = true; searchOpen = true },
                        onClear = viewModel::clearFilter, onOpenTime = { showTime = true },
                    )
                }
            }

            // ── right: level switcher and the map tools ──
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .then(if (wide) Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 8.dp, end = 12.dp)
                        else Modifier.padding(top = with(density) { searchBottomPx.toDp() }, end = 12.dp)),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LevelSwitcher(venue.levels, levelId, viewModel::setLevel, chromeHaze)
                val model25 = ui.saved.viewMode == ViewMode.MODEL
                ToolCapsule(chromeHaze, listOf(
                    MapTool(Icons.Rounded.Layers, stringResource(R.string.cd_toggle_view), active = model25) {
                        viewModel.setViewMode(if (model25) ViewMode.PLAN else ViewMode.MODEL)
                    },
                    MapTool(Icons.Rounded.ViewInAr, stringResource(R.string.cd_open_3d)) { onOpenImmersive(levelId, ui.saved.selectedId) },
                    MapTool(Icons.Rounded.HelpOutline, stringResource(R.string.cd_legend)) { showLegend = true },
                ))
                // Wide: the sheet is a centred card, so recenter joins the column instead of riding on the sheet,
                // where a short landscape screen put it on top of these tools.
                if (wide) GlassRoundButton(chromeHaze, Icons.Rounded.CenterFocusStrong, stringResource(R.string.cd_reset_view), viewModel::resetView)
            }

            // ── recenter (narrow): rides on top of the sheet and fades out when the sheet covers most of the map ──
            if (!wide) {
                val gap = with(density) { 60.dp.toPx() }
                GlassRoundButton(
                    chromeHaze, Icons.Rounded.CenterFocusStrong, stringResource(R.string.cd_reset_view), onClick = viewModel::resetView,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 12.dp)
                        .offset { IntOffset(0, (sheetTop(sheetState, h - peekPx) - gap).roundToInt()) }
                        .graphicsLayer { alpha = ((sheetTop(sheetState, h - peekPx) - h * 0.42f) / (h * 0.08f)).coerceIn(0f, 1f) },
                )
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

    // above the sheet: the confirmation burst (booked room, optimised route) and messages, clear of the tab bar
    SuccessBurst(celebrate, Modifier.align(Alignment.Center))
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = chromeInset + navBarBottom + 8.dp))
    }

    if (showFilters) FilterSheet(ui, viewModel, onDismiss = { showFilters = false })
    if (showLegend) LegendSheet(ui.venue, levelId, onDismiss = { showLegend = false })
    if (showTime) TimeSheet(ui, onPick = viewModel::setTime, onLive = viewModel::resumeLiveClock, onDismiss = { showTime = false })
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

private const val LEVEL_SWITCH_MS = 460
/** Drag handle above the header, and the gap below it. */
private val SHEET_HANDLE = 20.dp + 4.dp

/** Top edge of the bottom sheet in the scaffold's coordinates (read during layout or draw only). */
@OptIn(ExperimentalMaterial3Api::class)
private fun sheetTop(sheet: SheetState, fallback: Float): Float = runCatching { sheet.requireOffset() }.getOrDefault(fallback)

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
