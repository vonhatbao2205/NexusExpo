package com.nexus.expo.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.data.StartupAuthRepository
import com.nexus.expo.model.repository.SettingsRepository
import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Splash, recovery screen, or the first navigable destination. */
enum class StartDestination { Loading, Error, ResetPassword, Onboarding, Auth, Main }

/** Decides where the app starts (onboarding → auth → main) and exposes the theme preference. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: StartupAuthRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val authState: StateFlow<AuthState> = auth.authState
    /** A reset link signed the visitor in: the new-password screen comes before anything else. */
    val passwordRecovery: StateFlow<Boolean> = auth.passwordRecovery
    val authLinkFailed: StateFlow<Boolean> = auth.authLinkFailed

    val start: StateFlow<StartDestination> = combine(settings, authState, auth.startupFailed, passwordRecovery) { s, a, failed, recovery ->
        when {
            failed -> StartDestination.Error
            a is AuthState.Loading -> StartDestination.Loading
            recovery -> StartDestination.ResetPassword
            !s.onboardingDone -> StartDestination.Onboarding
            a is AuthState.SignedOut -> StartDestination.Auth
            else -> StartDestination.Main
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StartDestination.Loading)

    fun retryStartup() = auth.retryStartup()
    fun finishOnboarding() = viewModelScope.launch { settingsRepository.update { it.copy(onboardingDone = true) } }
    fun handleDeepLink(uri: String) = auth.handleDeepLink(uri)
    fun dismissAuthLinkFailure() = auth.dismissAuthLinkFailure()
}
