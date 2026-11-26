package com.nexus.expo.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.nexus.expo.designsystem.component.*
import com.nexus.expo.designsystem.theme.GlassSurface
import com.nexus.expo.designsystem.theme.LocalHazeState
import com.nexus.expo.designsystem.theme.NexusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-w400dp-h800dp-mdpi")
class ComponentScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun record(
        name: String,
        dark: Boolean,
        frameMillis: Long = 160,
        afterComposition: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            NexusTheme(darkTheme = dark) {
                Column(
                    Modifier.width(360.dp).testTag("components").background(NexusTheme.colors.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) { content() }
            }
        }
        afterComposition()
        compose.mainClock.advanceTimeBy(frameMillis)
        val theme = if (dark) "dark" else "light"
        compose.onNodeWithTag("components").captureRoboImage("src/test/screenshots/$name-$theme.png")
    }

    @Test fun controlsLight() = record("controls", false) { Controls() }
    @Test fun controlsDark() = record("controls", true) { Controls() }
    @Test fun listsLight() = record("lists", false) { Lists() }
    @Test fun listsDark() = record("lists", true) { Lists() }
    @Test fun statusLight() = record("status", false) { Status() }
    @Test fun statusDark() = record("status", true) { Status() }
    @Test fun searchLight() = search(false)
    @Test fun searchDark() = search(true)
    @Test fun celebrationLight() = celebration(false)
    @Test fun celebrationDark() = celebration(true)

    private fun search(dark: Boolean) = record("search", dark, frameMillis = 384, afterComposition = {
        val field = compose.onNode(hasSetTextAction() and hasText("Robotics"))
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        compose.mainClock.advanceTimeByFrame()
        field.assertIsFocused()
    }) {
        SearchField("", {}, "Search exhibitors")
        SearchField("Design", {}, "Search exhibitors")
        SearchField("Robotics", {}, "Search exhibitors")
    }

    private fun celebration(dark: Boolean) = record("celebration", dark, frameMillis = 864) {
        CompositionLocalProvider(LocalHazeState provides null) {
            GlassSurface(Modifier.fillMaxWidth()) {
                SuccessBurst(trigger = 1, modifier = Modifier.align(Alignment.Center))
            }
        }
    }

    @Composable private fun Controls() {
        val icon = Icons.Rounded.Place
        ButtonTone.entries.forEach { NexusButton(it.name, {}, tone = it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip("All", false, {})
            FilterChip("Saved", true, {})
            MapControlButton(icon, "Map", {})
            IconCircle(icon, "Locate", {})
        }
        ActionTile(icon, "Show on map", {})
        SegmentedTabs(listOf("Today", "Tomorrow"), 1, {})
        SearchField("", {}, "Search exhibitors")
    }

    @Composable private fun Lists() {
        val color = NexusTheme.colors.signal
        ScreenHeader("Agenda", overline = "Nexus Expo")
        SectionHeader("Meet the speakers", action = "See all", onAction = {})
        GroupedList {
            ListRow("Opening keynote", icon = Icons.Rounded.Place, subtitle = "Main hall")
            Divider()
            ListRow("Panel discussion", onClick = {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar("Kim Le", color)
            AvatarStack(listOf("Kim Le", "Minh Tran", "Mai Dao", "An Vu").map { it to color })
            Monogram("NX", color)
        }
        NexusCard { StatCell("Capacity", "200") }
        Hairline()
        EmptyState(Icons.Rounded.Place, "No saved booths", "Add a booth to your plan.") {
            TextAction("Explore", {})
        }
    }

    @Composable private fun Status() {
        val signal = NexusTheme.colors.signal
        StatusTone.entries.forEach { StatusPill(it.name, it) }
        CodeTag("G12", signal)
        LiveDot(signal)
        ProgressLine(0.65f, signal)
    }
}
