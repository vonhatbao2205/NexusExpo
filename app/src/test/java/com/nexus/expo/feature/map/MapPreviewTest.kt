package com.nexus.expo.feature.map

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.nexus.expo.R
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.core.LandmarkStoreEntryPoint
import com.nexus.expo.core.MapFocusBus
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.routing.KotlinRouteEngine
import com.nexus.expo.testing.BaselineRooms
import com.nexus.expo.testing.MemoryFavorites
import com.nexus.expo.testing.MemoryPlan
import com.nexus.expo.testing.MemoryRegistrations
import com.nexus.expo.testing.VenueFixture
import com.nexus.expo.ui.LogoStoreEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the real map screen at fixed cameras so changes to the map's look can be judged without a device.
 * Runs only with `-PmapPreview` and writes `app/build/map-previews/<name>.png`; these images are never baselines.
 *
 * ```sh
 * nix develop --command ./gradlew :app:testDebugUnitTest --tests 'com.nexus.expo.feature.map.MapPreviewTest' -PmapPreview
 * ```
 *
 * Every shot folds the summary so the map gets the whole screen above the one-line bar, with three plan stops and a
 * favourite so plan pins, the route and favourite marks show. The clock is simulated: 10:40 on day one (two stages
 * live), or 19:10 for the night plan.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-xhdpi")
class MapPreviewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val venue = VenueFixture.dataset
    private val clock = ExpoClock()
    private val plan = MemoryPlan()
    private val favorites = MemoryFavorites()
    private var model: MapViewModel? = null

    @Before fun onlyWhenAsked() = assumeTrue("run with -PmapPreview", System.getProperty("nexus.mapPreview") == "true")

    @After fun dispose() { model?.viewModelScope?.cancel() }

    // ── Level 1, 2.5D model ──
    @Test fun overview() = shot("l1-overview")
    @Test fun overviewDark() = shot("l1-overview-dark", dark = true)
    @Test fun overviewNight() = shot("l1-overview-night", minute = NIGHT)
    @Test fun districtRobotics() = shot("l1-district-robotics", focus = venue.zoneById.getValue("ROBOTICS").labelAnchor.let { it.x to it.y }, dpPerMetre = 3.0f)
    @Test fun districtSpace() = shot("l1-district-space", focus = venue.zoneById.getValue("SPACE").labelAnchor.let { it.x to it.y }, dpPerMetre = 3.0f)
    @Test fun districtGaming() = shot("l1-district-gaming", focus = venue.zoneById.getValue("GAMING").labelAnchor.let { it.x to it.y }, dpPerMetre = 3.0f)
    @Test fun districtGamingNight() = shot("l1-district-gaming-night", focus = venue.zoneById.getValue("GAMING").labelAnchor.let { it.x to it.y }, dpPerMetre = 3.0f, minute = NIGHT)
    @Test fun districtGreen() = shot("l1-district-green", focus = venue.zoneById.getValue("GREEN").labelAnchor.let { it.x to it.y }, dpPerMetre = 3.0f)
    @Test fun detailRobotics() = shot("l1-detail-robotics", focus = 262f to 300f, dpPerMetre = 6.5f)
    @Test fun detailArts() = shot("l1-detail-arts", focus = venue.zoneById.getValue("DIGITAL_ARTS").labelAnchor.let { it.x to it.y }, dpPerMetre = 6.5f)
    @Test fun detailMobility() = shot("l1-detail-mobility", focus = venue.zoneById.getValue("MOBILITY").labelAnchor.let { it.x to it.y }, dpPerMetre = 6.5f)
    @Test fun detailSpacePavilion() = shot("l1-detail-space-pavilion", focus = venue.objectById.getValue("SPC-31").center.let { it.x to it.y }, dpPerMetre = 11f)
    @Test fun detailMobilityPavilions() = shot("l1-detail-mobility-pavilions", focus = venue.objectById.getValue("MOB-21").center.let { it.x to it.y }, dpPerMetre = 11f)
    @Test fun detailGreen() = shot("l1-detail-green", focus = venue.objectById.getValue("GRN-10").center.let { it.x to it.y }, dpPerMetre = 9f)
    @Test fun detailArena() = shot("l1-detail-arena", focus = venue.objectById.getValue("GAM-STAGE").center.let { it.x to it.y }, dpPerMetre = 7f)
    @Test fun detailCoreNight() = shot("l1-detail-core-night", focus = venue.objectById.getValue("CORE-HALL").center.let { it.x to it.y }, dpPerMetre = 6f, minute = NIGHT)
    @Test fun detailRoboticsNight() = shot("l1-detail-robotics-night", focus = 262f to 300f, dpPerMetre = 6.5f, minute = NIGHT)
    @Test fun detailRoboticsDark() = shot("l1-detail-robotics-dark", focus = 262f to 300f, dpPerMetre = 6.5f, dark = true)
    @Test fun detailSelected() = shot("l1-detail-selected", focus = 262f to 300f, dpPerMetre = 6.5f, selected = "ROB-05")
    @Test fun detailFiltered() = shot(
        "l1-detail-filtered", focus = 262f to 300f, dpPerMetre = 6.5f,
        filter = MapFilter(statuses = setOf(StatusFilter.LIMITED, StatusFilter.FULL, StatusFilter.CLOSED)),
    )

    @Test fun robotArenaLive() = shot("l1-detail-robot-arena-live", focus = 269f to 327f, dpPerMetre = 6.5f, minute = 685)

    // ── Close-ups of one gallery stand (saw-tooth roof) and one box stand ──
    @Test fun closeGallery() = shot("l1-close-gallery-a16", focus = 116.5f to 231.4f, dpPerMetre = 14f)
    @Test fun closeGallerySelected() = shot("l1-close-gallery-a16-selected", focus = 116.5f to 231.4f, dpPerMetre = 14f, selected = "ART-16")
    @Test fun closeGalleryNight() = shot("l1-close-gallery-a16-night", focus = 116.5f to 231.4f, dpPerMetre = 14f, minute = NIGHT)
    @Test fun closeBox() = shot("l1-close-box-r14", focus = 262f to 300f, dpPerMetre = 14f)

    // ── Landscape (navigation rail, short sheet header) ──
    @Test @Config(qualifiers = "en-rUS-w891dp-h411dp-land-xhdpi") fun landscapeOverview() = shot("land-l1-overview")
    @Test @Config(qualifiers = "en-rUS-w891dp-h411dp-land-xhdpi")
    fun landscapeSelected() = shot("land-l1-detail-selected", focus = 262f to 300f, dpPerMetre = 6.5f, selected = "ROB-05")
    /** The map sits right of the navigation rail and must not draw over it, panned or not. */
    @Test @Config(qualifiers = "en-rUS-w891dp-h411dp-land-xhdpi")
    fun landscapeBesideRail() = shot("land-l1-beside-rail", focus = 190f to 250f, dpPerMetre = 6.5f, besideRail = true)
    @Test @Config(qualifiers = "en-rUS-w891dp-h411dp-land-xhdpi")
    fun landscapeSearchOpen() = shot("land-l1-search-open", besideRail = true, openSearch = true)
    @Test fun searchOpen() = shot("l1-search-open", openSearch = true)
    /** A short landscape phone (800 x 360 dp) with a place open in the pulled-up sheet. */
    @Test @Config(qualifiers = "en-rUS-w800dp-h360dp-land-xhdpi")
    fun landscapeShortDetails() = shot("land-short-details", focus = 262f to 300f, dpPerMetre = 6.5f, selected = "ROB-36",
        besideRail = true, openTab = "Details")

    // ── The legend sheet (a separate window, so the whole screen is captured) ──
    @Test fun legend() {
        compose.mainClock.autoAdvance = false
        compose.setContent { NexusTheme(darkTheme = false) { com.nexus.expo.feature.map.sheet.LegendSheet(venue, 1, onDismiss = {}) } }
        repeat(8) { compose.mainClock.advanceTimeBy(250); Thread.sleep(30) }
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/map-previews/legend.png",
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record))
    }

    // ── Level 1, flat plan ──
    @Test fun planDistrict() = shot("l1-plan-district", focus = 210f to 260f, dpPerMetre = 3.0f, view = ViewMode.PLAN)

    // ── Level 2 ──
    @Test fun level2Overview() = shot("l2-overview", level = 2)
    @Test fun level2Conference() = shot("l2-conference", level = 2, focus = 212f to 180f, dpPerMetre = 4.8f)
    @Test fun level2ConferenceNight() = shot("l2-conference-night", level = 2, focus = 212f to 180f, dpPerMetre = 4.8f, minute = NIGHT)
    @Test fun level2Detail() = shot("l2-detail", level = 2, focus = venue.zoneById.getValue("LAUNCHPAD").labelAnchor.let { it.x to it.y }, dpPerMetre = 5f)

    @Test fun studioLive() = shot("l2-detail-studio-live", level = 2, focus = 248f to 214f, dpPerMetre = 7f)

    private fun shot(
        name: String,
        level: Int = 1,
        focus: Pair<Float, Float>? = null,
        dpPerMetre: Float? = null,
        view: ViewMode = ViewMode.MODEL,
        minute: Int = MORNING,
        dark: Boolean = false,
        selected: String? = null,
        filter: MapFilter = MapFilter(),
        besideRail: Boolean = false,
        openSearch: Boolean = false,
        openTab: String? = null,
    ) {
        clock.setSimulated(1, minute)
        val saved = MapSavedState(
            levelId = level, selectedId = selected, viewMode = view, filter = filter,
            cameraCenterX = focus?.first, cameraCenterY = focus?.second, cameraDpPerMetre = dpPerMetre,
            summaryCollapsed = true,
        )
        val handle = SavedStateHandle(mapOf("map_state" to Json.encodeToString(MapSavedState.serializer(), saved)))
        val logos = EntryPointAccessors.fromApplication(compose.activity, LogoStoreEntryPoint::class.java).logoStore()
        val pictures = EntryPointAccessors.fromApplication(compose.activity, LandmarkStoreEntryPoint::class.java).landmarkStore()
        val vm = runBlocking {
            listOf("ROB-05", "ROB-14", "ROB-STAGE").forEach { plan.add(it, if (it.endsWith("STAGE")) PlanItemKind.HALL else PlanItemKind.BOOTH) }
            favorites.toggle("ROB-07")
            // the canvas decodes logos in the background; warm the store so every shot has them
            venue.exhibitors.forEach { logos.load(it.id, maxPx = 96) }
            pictures.forLevel(venue.objectsOnLevel(level), maxPx = 112)
            MapViewModel(handle, VenueFixture, plan, favorites, MemoryRegistrations(), BaselineRooms(), KotlinRouteEngine(), clock,
                MapFocusBus(), PreviewSettings()).also { m ->
                withContext(Dispatchers.Default) { withTimeout(10_000) { m.state.filterNotNull().first { it.minute == minute } } }
            }
        }
        model = vm
        // The night plan animates forever (glow, live pulses), so the clock is stepped by hand instead of waiting for
        // idle; the short sleeps let the background logo decode land between frames.
        compose.mainClock.autoAdvance = false
        compose.setContent {
            NexusTheme(darkTheme = dark) {
                if (besideRail) {
                    // Stand-in for MainShell's navigation rail, drawn first like the real one.
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxHeight().width(96.dp).background(Color(0xFFFF2E63)))
                        Box(Modifier.weight(1f)) { MapScreen(onOpenImmersive = { _, _ -> }, onOpenSession = {}, viewModel = vm) }
                    }
                } else {
                    MapScreen(onOpenImmersive = { _, _ -> }, onOpenSession = {}, viewModel = vm)
                }
            }
        }
        repeat(12) {
            compose.mainClock.advanceTimeBy(250)
            Thread.sleep(40)
        }
        if (openTab != null) {
            compose.onNodeWithText(openTab).performClick()
            repeat(6) { compose.mainClock.advanceTimeBy(250); Thread.sleep(20) }
        }
        if (openSearch) {
            compose.onNodeWithContentDescription(compose.activity.getString(R.string.search_open)).performClick()
            repeat(6) { compose.mainClock.advanceTimeBy(250); Thread.sleep(20) }
        }
        compose.onRoot().captureRoboImage(
            "build/map-previews/$name.png",
            roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
    }

    private class PreviewSettings : com.nexus.expo.model.repository.SettingsRepository {
        override val settings = MutableStateFlow(AppSettings())
        override suspend fun update(transform: (AppSettings) -> AppSettings) { settings.value = transform(settings.value) }
    }

    private companion object {
        const val MORNING = 10 * 60 + 40
        const val NIGHT = 19 * 60 + 10
    }
}
