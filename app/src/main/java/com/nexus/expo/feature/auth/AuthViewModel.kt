package com.nexus.expo.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.user.AuthError
import com.nexus.expo.model.user.AuthResult
import com.nexus.expo.model.user.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

data class AuthUiState(val loading: Boolean = false, val error: AuthError? = null, val info: Boolean = false)

sealed interface AuthEvent {
    data object SignedIn : AuthEvent
    data class NeedsConfirmation(val email: String) : AuthEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state = _state.asStateFlow()
    private val events = Channel<AuthEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    fun signIn(email: String, password: String) = run { handle(auth.signIn(email.trim(), password), email) }
    fun signUp(name: String, email: String, password: String) = run { handle(auth.signUp(email.trim(), password, name.trim()), email) }
    fun continueAsGuest() = viewModelScope.launch { auth.continueAsGuest(); events.send(AuthEvent.SignedIn) }
    fun resend(email: String) = run { simple(auth.resendConfirmation(email.trim())) }
    fun sendReset(email: String) = run { simple(auth.sendPasswordReset(email.trim())) }
    val authState: StateFlow<AuthState> = auth.authState
    /** Success leaves `info` set, which the new-password screen shows as its done state. */
    fun updatePassword(password: String) = run { simple(auth.updatePassword(password)) }
    fun cancelPasswordRecovery() = viewModelScope.launch { auth.cancelPasswordRecovery() }
    fun clearError() { _state.value = _state.value.copy(error = null) }

    private fun run(block: suspend () -> Unit) = viewModelScope.launch {
        _state.value = AuthUiState(loading = true)
        block()
    }

    private suspend fun handle(r: AuthResult, email: String) {
        when (r) {
            AuthResult.Success -> { _state.value = AuthUiState(); events.send(AuthEvent.SignedIn) }
            is AuthResult.NeedsEmailConfirmation -> { _state.value = AuthUiState(); events.send(AuthEvent.NeedsConfirmation(r.email)) }
            is AuthResult.Failure -> _state.value = if (r.error == AuthError.EMAIL_NOT_CONFIRMED) {
                events.send(AuthEvent.NeedsConfirmation(email.trim())); AuthUiState()
            } else AuthUiState(error = r.error)
        }
    }

    private fun simple(r: AuthResult) {
        _state.value = when (r) {
            is AuthResult.Failure -> AuthUiState(error = r.error)
            else -> AuthUiState(info = true)
        }
    }
}
