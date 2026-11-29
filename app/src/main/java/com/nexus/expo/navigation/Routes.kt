package com.nexus.expo.navigation

import kotlinx.serialization.Serializable

@Serializable data object OnboardingRoute
@Serializable data object SignInRoute
@Serializable data object SignUpRoute
@Serializable data class VerifyEmailRoute(val email: String)
@Serializable data object ForgotPasswordRoute
@Serializable data object ResetPasswordRoute
@Serializable data object MainRoute
@Serializable data class SessionRoute(val sessionId: String)
@Serializable data object BadgeRoute
@Serializable data object SettingsRoute
@Serializable data object EditProfileRoute
@Serializable data class ImmersiveRoute(val levelId: Int, val objectId: String? = null)
