package com.nexus.expo.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import com.nexus.expo.ui.LocalNavAnimatedVisibilityScope
import com.nexus.expo.ui.LocalSharedTransitionScope
import androidx.compose.animation.core.tween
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
import com.nexus.expo.designsystem.theme.NexusMotion
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.auth.AuthLinkFailedDialog
import com.nexus.expo.feature.auth.ForgotPasswordScreen
import com.nexus.expo.feature.auth.ResetPasswordScreen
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NexusApp(vm: AppViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val start by vm.start.collectAsStateWithLifecycle()
    val auth by vm.authState.collectAsStateWithLifecycle()
    val recovery by vm.passwordRecovery.collectAsStateWithLifecycle()
    val linkFailed by vm.authLinkFailed.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    NexusTheme(darkTheme = dark, reduceMotion = settings.reduceMotion) {
        Box(Modifier.fillMaxSize().background(NexusTheme.colors.background)) {
            if (start == StartDestination.Loading) return@Box
            val nav = rememberNavController()
            val startRoute: Any = remember {
                when (start) {
                    StartDestination.ResetPassword -> ResetPasswordRoute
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
            // A reset link opened while the app is running: the new password comes first, wherever the visitor was.
            LaunchedEffect(recovery) {
                val dest = nav.currentDestination ?: return@LaunchedEffect
                if (recovery && !dest.hasRoute<ResetPasswordRoute>()) {
                    nav.navigate(ResetPasswordRoute) { popUpTo(0) { inclusive = true } }
                }
            }
            if (linkFailed) AuthLinkFailedDialog(onDismiss = vm::dismissAuthLinkFailure)
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NexusNavHost(nav, startRoute, vm)
                }
            }
        }
    }
}

@Composable
private fun NexusNavHost(nav: NavHostController, start: Any, vm: AppViewModel) {
    fun toMain() = nav.navigate(MainRoute) { popUpTo(0) { inclusive = true } }
    NavHost(
        navController = nav,
        startDestination = start,
        // Shared-axis X: the new screen slides in a short distance while the old one recedes, both on emphasized easing.
        enterTransition = {
            slideInHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { it / 6 } +
                fadeIn(tween(NexusMotion.MEDIUM, delayMillis = 40, easing = NexusMotion.EmphasizedDecelerate))
        },
        exitTransition = {
            slideOutHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { -it / 10 } +
                fadeOut(tween(NexusMotion.SHORT, easing = NexusMotion.EmphasizedAccelerate))
        },
        popEnterTransition = {
            slideInHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { -it / 10 } +
                fadeIn(tween(NexusMotion.MEDIUM, delayMillis = 40, easing = NexusMotion.EmphasizedDecelerate))
        },
        popExitTransition = {
            slideOutHorizontally(tween(NexusMotion.LONG, easing = NexusMotion.Emphasized)) { it / 6 } +
                fadeOut(tween(NexusMotion.SHORT, easing = NexusMotion.EmphasizedAccelerate))
        },
    ) {
        screen<OnboardingRoute> {
            OnboardingScreen(onDone = {
                vm.finishOnboarding()
                nav.navigate(SignInRoute) { popUpTo(0) { inclusive = true } }
            })
        }
        screen<SignInRoute> {
            SignInScreen(
                onSignedIn = ::toMain,
                onCreateAccount = { nav.navigate(SignUpRoute) },
                onForgot = { nav.navigate(ForgotPasswordRoute) },
                onNeedsConfirmation = { email -> nav.navigate(VerifyEmailRoute(email)) },
            )
        }
        screen<SignUpRoute> {
            SignUpScreen(
                onBack = { nav.popBackStack() },
                onSignedIn = ::toMain,
                onNeedsConfirmation = { email -> nav.navigate(VerifyEmailRoute(email)) { popUpTo(SignInRoute) } },
            )
        }
        screen<VerifyEmailRoute> { entry ->
            VerifyEmailScreen(email = entry.toRoute<VerifyEmailRoute>().email, onBackToSignIn = {
                nav.navigate(SignInRoute) { popUpTo(0) { inclusive = true } }
            })
        }
        screen<ForgotPasswordRoute> { ForgotPasswordScreen(onBack = { nav.popBackStack() }) }
        screen<ResetPasswordRoute> { ResetPasswordScreen(onDone = ::toMain) }
        screen<MainRoute> {
            MainShell(
                onOpenSession = { nav.navigate(SessionRoute(it)) },
                onOpenImmersive = { level, obj -> nav.navigate(ImmersiveRoute(level, obj)) },
                onOpenBadge = { nav.navigate(BadgeRoute) },
                onOpenSettings = { nav.navigate(SettingsRoute) },
                onEditProfile = { nav.navigate(EditProfileRoute) },
                onSignIn = { nav.navigate(SignInRoute) },
            )
        }
        screen<SessionRoute>(hero = true) { entry ->
            SessionDetailScreen(
                sessionId = entry.toRoute<SessionRoute>().sessionId,
                onBack = { nav.popBackStack() },
                onShowOnMap = { nav.popBackStack(MainRoute, inclusive = false) },
                onOpenSession = { nav.navigate(SessionRoute(it)) },
            )
        }
        screen<BadgeRoute>(hero = true) { BadgeScreen(onBack = { nav.popBackStack() }) }
        screen<SettingsRoute> { SettingsScreen(onBack = { nav.popBackStack() }) }
        screen<EditProfileRoute> { EditProfileScreen(onBack = { nav.popBackStack() }) }
        screen<ImmersiveRoute> { entry ->
            val r = entry.toRoute<ImmersiveRoute>()
            ImmersiveRouteScreen(levelId = r.levelId, objectId = r.objectId, onBack = { nav.popBackStack() })
        }
    }
}

/**
 * A destination whose content can take part in shared-element transitions (provides its visibility scope).
 * Destinations entered through a container transform ([hero]) only cross-fade, so the shared element leads the motion.
 */
private inline fun <reified T : Any> NavGraphBuilder.screen(hero: Boolean = false, crossinline content: @Composable (NavBackStackEntry) -> Unit) {
    if (hero) {
        composable<T>(
            enterTransition = { fadeIn(tween(NexusMotion.MEDIUM, easing = NexusMotion.EmphasizedDecelerate)) },
            exitTransition = { fadeOut(tween(NexusMotion.MEDIUM)) },
            popEnterTransition = { fadeIn(tween(NexusMotion.MEDIUM, easing = NexusMotion.EmphasizedDecelerate)) },
            popExitTransition = { fadeOut(tween(NexusMotion.MEDIUM)) },
        ) { entry -> CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) { content(entry) } }
    } else {
        composable<T> { entry -> CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) { content(entry) } }
    }
}
