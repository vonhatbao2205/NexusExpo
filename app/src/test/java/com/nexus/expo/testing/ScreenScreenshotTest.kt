package com.nexus.expo.testing

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.takahirom.roborazzi.captureRoboImage
import com.nexus.expo.R
import com.nexus.expo.core.ExpoClock
import com.nexus.expo.core.MapFocusBus
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.agenda.AgendaScreen
import com.nexus.expo.feature.agenda.AgendaViewModel
import com.nexus.expo.feature.exhibitors.ExhibitorsScreen
import com.nexus.expo.feature.exhibitors.ExhibitorsViewModel
import com.nexus.expo.feature.profile.BadgeScreen
import com.nexus.expo.feature.profile.ProfileScreen
import com.nexus.expo.feature.profile.ProfileViewModel
import com.nexus.expo.feature.session.SessionDetailScreen
import com.nexus.expo.feature.session.SessionDetailViewModel
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.repository.SettingsRepository
import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.user.PlanItemKind
import com.nexus.expo.ui.LogoStoreEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val DEVICE = "w411dp-h891dp-mdpi"
private const val VI = "vi-rVN-$DEVICE"
private const val LANDSCAPE = "en-rUS-w891dp-h411dp-land-mdpi"

/** Records the public screen entry points with fixture repositories and a paused Compose clock. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "en-rUS-$DEVICE")
class ScreenScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val venue = VenueFixture.dataset
    private val keynote = venue.sessionById.getValue("KEY-11")
    private val clock = ExpoClock().apply { setSimulated(1, 9 * 60 + 45) }
    private val plan = MemoryPlan()
    private val registrations = MemoryRegistrations()
    private val favorites = MemoryFavorites()
    private lateinit var model: ViewModel

    @After fun disposeModel() {
        if (::model.isInitialized) model.viewModelScope.cancel()
    }

    @Test fun agendaLight() = agenda(false)
    @Test fun agendaDark() = agenda(true)
    @Test @Config(qualifiers = VI) fun agendaVietnameseLight() = agenda(false, "vi")
    @Test @Config(qualifiers = VI) fun agendaVietnameseDark() = agenda(true, "vi")
    @Test fun exhibitorsLight() = exhibitors(false)
    @Test fun exhibitorsDark() = exhibitors(true)
    @Test fun profileLight() = profile(false)
    @Test fun profileDark() = profile(true)
    @Test fun sessionDetailLight() = sessionDetail(false)
    @Test fun sessionDetailDark() = sessionDetail(true)
    @Test @Config(qualifiers = LANDSCAPE) fun agendaLandscapeLight() = agenda(false, landscape = true)
    @Test @Config(qualifiers = LANDSCAPE) fun exhibitorsLandscapeLight() = exhibitors(false, landscape = true)
    @Test @Config(qualifiers = LANDSCAPE) fun profileLandscapeLight() = profile(false, landscape = true)
    @Test @Config(qualifiers = LANDSCAPE) fun sessionDetailLandscapeLight() = sessionDetail(false, landscape = true)
    @Test fun badge() = badge(landscape = false)
    @Test @Config(qualifiers = LANDSCAPE) fun badgeLandscape() = badge(landscape = true)

    private fun agenda(dark: Boolean, language: String = "en", landscape: Boolean = false) {
        runBlocking { plan.add(keynote.id, PlanItemKind.SESSION) }
        val vm = AgendaViewModel(SavedStateHandle(), VenueFixture, plan, registrations, clock)
        record("agenda", dark, vm, clock.time.value.label, language, landscape) {
            AgendaScreen(onOpenSession = {}, vm = vm)
        }
    }

    private fun exhibitors(dark: Boolean, landscape: Boolean = false) {
        val sorted = venue.exhibitors.sortedBy { it.name.lowercase() }
        val store = EntryPointAccessors.fromApplication(compose.activity, LogoStoreEntryPoint::class.java).logoStore()
        runBlocking {
            favorites.toggle(sorted.first().boothId)
            // Even a row containing only its 48 dp logo takes this much height.
            // At mdpi ExhibitorLogo requests the 96 px decode for these tiles.
            sorted.take(1 + 891 / 48).forEach { store.load(it.id, maxPx = 96) }
        }
        val vm = ExhibitorsViewModel(VenueFixture, favorites)
        record("exhibitors", dark, vm, sorted.first().name, landscape = landscape) {
            ExhibitorsScreen(onShowOnMap = {}, vm = vm)
        }
    }

    private fun profile(dark: Boolean, landscape: Boolean = false) {
        runBlocking {
            registrations.register(keynote.id)
            plan.add(keynote.id, PlanItemKind.SESSION)
            favorites.toggle(venue.exhibitors.first().boothId)
        }
        val vm = ProfileViewModel(VenueFixture, GuestAccount, DefaultSettings(), plan, registrations, BaselineRooms(), favorites)
        // in landscape the itinerary is below the fold; the guest line under the name is on screen
        val visible = if (landscape) compose.activity.getString(R.string.guest_sub) else keynote.title
        record("profile", dark, vm, visible, landscape = landscape) {
            ProfileScreen(onOpenBadge = {}, onOpenSettings = {}, onEditProfile = {}, onOpenSession = {},
                onSignIn = {}, onShowOnMap = {}, vm = vm)
        }
    }

    /** The entry pass: upright in portrait, on its side in landscape so the QR code keeps its full size. */
    private fun badge(landscape: Boolean) {
        val vm = ProfileViewModel(VenueFixture, GuestAccount, DefaultSettings(), plan, registrations, BaselineRooms(), favorites)
        record("badge", dark = false, vm, compose.activity.getString(R.string.badge_title), landscape = landscape) {
            BadgeScreen(onBack = {}, vm = vm)
        }
    }

    private fun sessionDetail(dark: Boolean, landscape: Boolean = false) {
        val handle = SavedStateHandle(mapOf("sessionId" to keynote.id))
        val vm = SessionDetailViewModel(handle, VenueFixture, plan, registrations, MapFocusBus(), clock)
        record("session-detail", dark, vm, keynote.title, landscape = landscape) {
            SessionDetailScreen(keynote.id, onBack = {}, onShowOnMap = {}, onOpenSession = {}, vm = vm)
        }
    }

    private fun record(
        name: String,
        dark: Boolean,
        vm: ViewModel,
        visibleText: String,
        language: String = "en",
        landscape: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        model = vm
        compose.mainClock.autoAdvance = false
        compose.setContent { NexusTheme(darkTheme = dark, content = content) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(visibleText).assertIsDisplayed()
        assertEquals(language, compose.activity.resources.configuration.locales[0].language)
        val theme = if (dark) "dark" else "light"
        compose.onRoot()
            .assertWidthIsEqualTo(if (landscape) 891.dp else 411.dp)
            .assertHeightIsEqualTo(if (landscape) 411.dp else 891.dp)
            .captureRoboImage("src/test/screenshots/$name-$language-$theme${if (landscape) "-land" else ""}.png")
    }
}

private class DefaultSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings) { settings.value = transform(settings.value) }
}

/** Read-only guest account used to render the local pass and itinerary. */
private object GuestAccount : AuthRepository {
    override val authState = MutableStateFlow<AuthState>(AuthState.Guest)
    private fun readOnly(): Nothing = error("Screenshot guest account is read-only")
    override suspend fun signUp(email: String, password: String, displayName: String) = readOnly()
    override suspend fun signIn(email: String, password: String) = readOnly()
    override suspend fun resendConfirmation(email: String) = readOnly()
    override suspend fun sendPasswordReset(email: String) = readOnly()
    override val passwordRecovery = MutableStateFlow(false)
    override val authLinkFailed = MutableStateFlow(false)
    override fun dismissAuthLinkFailure() = readOnly()
    override suspend fun updatePassword(password: String) = readOnly()
    override suspend fun cancelPasswordRecovery() = readOnly()
    override suspend fun continueAsGuest() = readOnly()
    override suspend fun signOut() = readOnly()
    override suspend fun deleteAccount() = readOnly()
    override suspend fun updateProfile(displayName: String, company: String, jobTitle: String, interests: List<String>) = readOnly()
    override fun handleDeepLink(uri: String) = readOnly()
}
