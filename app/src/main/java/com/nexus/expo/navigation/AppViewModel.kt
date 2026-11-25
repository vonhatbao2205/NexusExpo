package com.nexus.expo.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.model.repository.AuthRepository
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

enum class StartDestination { Loading, Onboarding, Auth, Main }

/** Decides where the app starts (onboarding → auth → main) and exposes the theme preference. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val auth: AuthRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings
    val authState: StateFlow<AuthState> = auth.authState

    val start: StateFlow<StartDestination> = combine(settingsRepository.settings, auth.authState) { s, a ->
        when {
            a is AuthState.Loading -> StartDestination.Loading
            !s.onboardingDone -> StartDestination.Onboarding
            a is AuthState.SignedOut -> StartDestination.Auth
            else -> StartDestination.Main
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StartDestination.Loading)

    fun finishOnboarding() = viewModelScope.launch { settingsRepository.update { it.copy(onboardingDone = true) } }
    fun handleDeepLink(uri: String) = auth.handleDeepLink(uri)
}
