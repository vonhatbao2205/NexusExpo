package com.nexus.expo.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode.Companion.RemeasureToBounds
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.geometry.Rect
import com.nexus.expo.designsystem.theme.NexusMotion

/** The [SharedTransitionScope] around the app's NavHost, or null outside it (previews, tests). */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The animated-visibility scope of the current navigation destination. */
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

private val boundsSpring = BoundsTransform { _, _ -> spring(dampingRatio = 0.86f, stiffness = 380f, visibilityThreshold = Rect.VisibilityThreshold) }

/**
 * Container transform between destinations: the element with the same [key] on the old screen grows into this one
 * (Agenda card → session hero, profile pass → full-screen pass). A no-op when no shared scope is available.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedContainer(key: Any, shape: RoundedCornerShape): Modifier {
    if (com.nexus.expo.designsystem.theme.LocalReduceMotion.current) return this
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            enter = fadeIn(tween(NexusMotion.MEDIUM, easing = NexusMotion.EmphasizedDecelerate)),
            exit = fadeOut(tween(NexusMotion.SHORT, easing = NexusMotion.EmphasizedAccelerate)),
            boundsTransform = boundsSpring,
            resizeMode = RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/** True while a shared-element transition is running (lets screens skip their own entrance animation). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun sharedTransitionActive(): Boolean = LocalSharedTransitionScope.current?.isTransitionActive == true


/**
 * Lets secondary content of a destination follow its shared hero: it rises in slightly after the container transform
 * starts and fades out quickly on the way back. A no-op outside navigation.
 */
@Composable
fun Modifier.followHero(delayMillis: Int = 120): Modifier {
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(visibility) {
        this@followHero.animateEnterExit(
            enter = fadeIn(tween(NexusMotion.MEDIUM, delayMillis = delayMillis, easing = NexusMotion.EmphasizedDecelerate)) +
                slideInVertically(tween(NexusMotion.LONG, delayMillis = delayMillis, easing = NexusMotion.EmphasizedDecelerate)) { it / 12 },
            exit = fadeOut(tween(NexusMotion.SHORT)),
        )
    }
}

/** Draws this content above shared elements while a transition runs (cards that overlap a morphing hero). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.aboveSharedElements(z: Float = 1f): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    return with(shared) { this@aboveSharedElements.renderInSharedTransitionScopeOverlay(zIndexInOverlay = z) }
}
