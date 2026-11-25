package com.nexus.expo.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.auth.ForgotPasswordScreen
import com.nexus.expo.feature.auth.SignInScreen
import com.nexus.expo.feature.auth.SignUpScreen
import com.nexus.expo.feature.auth.VerifyEmailScreen
import com.nexus.expo.feature.immersive.ImmersiveRouteScreen
import com.nexus.expo.feature.main.MainShell
import com.nexus.expo.feature.onboarding.OnboardingScreen
import com.nexus.expo.feature.profile.BadgeScreen
import com.nexus.expo.feature.profile.EditProfileScreen
import com.nexus.expo.feature.profile.SettingsScreen
import com.nexus.expo.feature.session.SessionDetailScreen
import com.nexus.expo.model.user.AuthState
import com.nexus.expo.model.user.ThemeMode

@Composable
fun NexusApp(vm: AppViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val start by vm.start.collectAsStateWithLifecycle()
    val auth by vm.authState.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    NexusTheme(darkTheme = dark) {
        Box(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            if (start == StartDestination.Loading) return@Box
            val nav = rememberNavController()
            val startRoute: Any = remember {
                when (start) {
                    StartDestination.Onboarding -> OnboardingRoute
                    StartDestination.Auth -> SignInRoute
                    else -> MainRoute
                }
            }
            // Signing out (or deleting the account) from anywhere returns to the sign-in screen.
            LaunchedEffect(auth) {
                val dest = nav.currentDestination ?: return@LaunchedEffect
                val inAuthFlow = dest.hasRoute<OnboardingRoute>() || dest.hasRoute<SignInRoute>() || dest.hasRoute<SignUpRoute>() ||
                    dest.hasRoute<VerifyEmailRoute>() || dest.hasRoute<ForgotPasswordRoute>()
                if (auth is AuthState.SignedOut && !inAuthFlow) {
                    nav.navigate(SignInRoute) { popUpTo(0) { inclusive = true } }
                }
            }
            NexusNavHost(nav, startRoute, vm)
        }
    }
}

@Composable
private fun NexusNavHost(nav: NavHostController, start: Any, vm: AppViewModel) {
    fun toMain() = nav.navigate(MainRoute) { popUpTo(0) { inclusive = true } }
    NavHost(
        navController = nav,
        startDestination = start,
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(onDone = {
                vm.finishOnboarding()
                nav.navigate(SignInRoute) { popUpTo(0) { inclusive = true } }
            })
        }
        composable<SignInRoute> {
            SignInScreen(
                onSignedIn = ::toMain,
                onCreateAccount = { nav.navigate(SignUpRoute) },
                onForgot = { nav.navigate(ForgotPasswordRoute) },
                onNeedsConfirmation = { email -> nav.navigate(VerifyEmailRoute(email)) },
            )
        }
        composable<SignUpRoute> {
            SignUpScreen(
                onBack = { nav.popBackStack() },
                onSignedIn = ::toMain,
                onNeedsConfirmation = { email -> nav.navigate(VerifyEmailRoute(email)) { popUpTo(SignInRoute) } },
            )
        }
        composable<VerifyEmailRoute> { entry ->
            VerifyEmailScreen(email = entry.toRoute<VerifyEmailRoute>().email, onBackToSignIn = {
                nav.navigate(SignInRoute) { popUpTo(0) { inclusive = true } }
            })
        }
        composable<ForgotPasswordRoute> { ForgotPasswordScreen(onBack = { nav.popBackStack() }) }
        composable<MainRoute> {
            MainShell(
                onOpenSession = { nav.navigate(SessionRoute(it)) },
                onOpenImmersive = { level, obj -> nav.navigate(ImmersiveRoute(level, obj)) },
                onOpenBadge = { nav.navigate(BadgeRoute) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
                onEditProfile = { nav.navigate(EditProfileRoute) },
                onSignIn = { nav.navigate(SignInRoute) },
            )
        }
        composable<SessionRoute> { entry ->
            SessionDetailScreen(
                sessionId = entry.toRoute<SessionRoute>().sessionId,
                onBack = { nav.popBackStack() },
                onShowOnMap = { nav.popBackStack(MainRoute, inclusive = false) },
                onOpenSession = { nav.navigate(SessionRoute(it)) },
            )
        }
        composable<BadgeRoute> { BadgeScreen(onBack = { nav.popBackStack() }) }
        composable<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }) }
        composable<EditProfileRoute> { EditProfileScreen(onBack = { nav.popBackStack() }) }
        composable<ImmersiveRoute> { entry ->
            val r = entry.toRoute<ImmersiveRoute>()
            ImmersiveRouteScreen(levelId = r.levelId, objectId = r.objectId, onBack = { nav.popBackStack() })
        }
    }
}
