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

    @Test fun resetLinkSendsTheVisitorToTheNewPasswordScreenBeforeAnythingElse() = runTest {
        val account = StartupAccount()
        val preferences = object : SettingsRepository {
            override val settings = MutableStateFlow(AppSettings(onboardingDone = false))
            override suspend fun update(transform: (AppSettings) -> AppSettings) { settings.value = transform(settings.value) }
        }
        val vm = track(AppViewModel(account, preferences))
        account.authState.value = AuthState.SignedIn(UserProfile("u1", "a@b.co", "A"))
        account.passwordRecovery.value = true
        runCurrent()
        assertEquals(StartDestination.ResetPassword, vm.start.value)
        account.passwordRecovery.value = false
        runCurrent()
        assertEquals(StartDestination.Onboarding, vm.start.value)
        preferences.update { it.copy(onboardingDone = true) }
        runCurrent()
        assertEquals(StartDestination.Main, vm.start.value)
    }

    private class StartupAccount : StartupAuthRepository {
        override val authState = MutableStateFlow<AuthState>(AuthState.Loading)
        override val startupFailed = MutableStateFlow(false)
        override fun retryStartup() { startupFailed.value = false }
        override suspend fun signUp(email: String, password: String, displayName: String) = error("unexpected sign-up")
        override suspend fun signIn(email: String, password: String) = error("unexpected sign-in")
        override suspend fun resendConfirmation(email: String) = error("unexpected email")
        override suspend fun sendPasswordReset(email: String) = error("unexpected reset")
        override val passwordRecovery = MutableStateFlow(false)
        override val authLinkFailed = MutableStateFlow(false)
        override fun dismissAuthLinkFailure() { authLinkFailed.value = false }
        override suspend fun updatePassword(password: String) = error("unexpected password update")
        override suspend fun cancelPasswordRecovery() = error("unexpected recovery cancel")
        override suspend fun continueAsGuest() = error("unexpected guest transition")
        override suspend fun signOut() = error("unexpected sign-out")
        override suspend fun deleteAccount() = error("unexpected deletion")
        override suspend fun updateProfile(displayName: String, company: String, jobTitle: String, interests: List<String>) =
            error("unexpected profile update")
        override fun handleDeepLink(uri: String) = false
    }
}
