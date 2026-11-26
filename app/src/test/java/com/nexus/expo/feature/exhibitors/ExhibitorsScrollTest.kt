package com.nexus.expo.feature.exhibitors

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.lifecycle.viewModelScope
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.testing.MemoryFavorites
import com.nexus.expo.testing.VenueFixture
import com.nexus.expo.ui.LocalTabReselects
import com.nexus.expo.ui.MainTab
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rUS-w411dp-h891dp-mdpi")
class ExhibitorsScrollTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val events = MutableSharedFlow<MainTab>(extraBufferCapacity = 1)
    private val vm = ExhibitorsViewModel(VenueFixture, MemoryFavorites())

    @After fun dispose() { vm.viewModelScope.cancel() }

    @Test fun reselectAfterEmptyFavoritesRestoresHeaderAndFirstExhibitor() {
        compose.setContent {
            CompositionLocalProvider(LocalTabReselects provides events) {
                NexusTheme(darkTheme = false, reduceMotion = true) { ExhibitorsScreen(onShowOnMap = {}, vm = vm) }
            }
        }
        val search = compose.onNodeWithText("Name, product, booth code…")
        val favorites = compose.onNodeWithContentDescription("Favourites")
        search.assertIsDisplayed()
        swipeListUp()
        search.assertIsNotDisplayed()
        favorites.performClick()
        compose.onNodeWithText("No places match").assertIsDisplayed()
        search.assertIsDisplayed()
        compose.runOnIdle { events.tryEmit(MainTab.Exhibitors) }

        favorites.performClick()
        swipeListUp()
        search.assertIsNotDisplayed()
        compose.runOnIdle { events.tryEmit(MainTab.Exhibitors) }
        search.assertIsDisplayed()
        val first = VenueFixture.dataset.exhibitors.minBy { it.name.lowercase() }
        compose.onNodeWithText(first.name).assertIsDisplayed()
    }

    private fun swipeListUp() {
        compose.onRoot().performTouchInput {
            swipe(Offset(centerX, height * 0.85f), Offset(centerX, height * 0.35f))
        }
    }
}
