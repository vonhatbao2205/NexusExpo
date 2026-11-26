package com.nexus.expo.navigation

import com.nexus.expo.data.StartupAuthRepository
import com.nexus.expo.model.repository.SettingsRepository
import com.nexus.expo.model.user.*
import com.nexus.expo.testing.ViewModelFixture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest : ViewModelFixture() {
    @Test fun failedLocalStartupReleasesSplashAndRetryRoutesUsingSavedSettings() = runTest {
        val account = StartupAccount()
        val preferences = object : SettingsRepository {
            override val settings = MutableStateFlow(AppSettings(onboardingDone = true))
            override suspend fun update(transform: (AppSettings) -> AppSettings) { settings.value = transform(settings.value) }
        }
        val vm = track(AppViewModel(account, preferences))
        runCurrent()
        assertEquals(StartDestination.Loading, vm.start.value)
        account.startupFailed.value = true
        runCurrent()
        assertEquals(StartDestination.Error, vm.start.value)
        vm.retryStartup()
        runCurrent()
        assertEquals(StartDestination.Loading, vm.start.value)
        account.authState.value = AuthState.Guest
        runCurrent()
        assertEquals(StartDestination.Main, vm.start.value)
        account.authState.value = AuthState.SignedOut
        runCurrent()
        assertEquals(StartDestination.Auth, vm.start.value)
        preferences.update { it.copy(onboardingDone = false) }
        runCurrent()
        assertEquals(StartDestination.Onboarding, vm.start.value)
    }

    private class StartupAccount : StartupAuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.Loading)
        override val startupFailed = MutableStateFlow(false)
        override fun retryStartup() { startupFailed.value = false }
        override suspend fun signUp(email: String, password: String, displayName: String) = error("unexpected sign-up")
        override suspend fun signIn(email: String, password: String) = error("unexpected sign-in")
        override suspend fun resendConfirmation(email: String) = error("unexpected email")
        override suspend fun sendPasswordReset(email: String) = error("unexpected reset")
        override suspend fun continueAsGuest() = error("unexpected guest transition")
        override suspend fun signOut() = error("unexpected sign-out")
        override suspend fun deleteAccount() = error("unexpected deletion")
        override suspend fun updateProfile(displayName: String, company: String, jobTitle: String, interests: List<String>) =
            error("unexpected profile update")
        override fun handleDeepLink(uri: String) = false
    }
}
