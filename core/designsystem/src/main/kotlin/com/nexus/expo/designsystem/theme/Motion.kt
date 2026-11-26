package com.nexus.expo.designsystem.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset

/**
 * Motion tokens. Durations follow Material 3 "emphasized" motion: things that enter decelerate into place,
 * things that leave accelerate away and are faster than entrances. Springs are used for anything driven by touch
 * (press feedback, indicators, sheets) because they keep velocity when interrupted.
 */
object NexusMotion {
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    const val SHORT = 150
    const val MEDIUM = 280
    const val LONG = 420

    /** Spring for position/size changes of indicators and cards. */
    fun <T> layoutSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.82f, stiffness = 420f)

    /** Fast, slightly bouncy spring for press feedback. */
    fun <T> pressSpring(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)

    fun <T> enterTween(duration: Int = MEDIUM): FiniteAnimationSpec<T> = tween(duration, easing = EmphasizedDecelerate)
    fun <T> exitTween(duration: Int = SHORT): FiniteAnimationSpec<T> = tween(duration, easing = EmphasizedAccelerate)

    /** Content appearing in place: fade + rise of a few dp + a hint of scale. */
    val riseIn: EnterTransition =
        fadeIn(tween(MEDIUM, easing = EmphasizedDecelerate)) +
            slideInVertically(tween(LONG, easing = EmphasizedDecelerate)) { it / 10 } +
            scaleIn(tween(LONG, easing = EmphasizedDecelerate), initialScale = 0.98f)

    val fadeThroughIn: EnterTransition =
        fadeIn(tween(MEDIUM, delayMillis = 60, easing = EmphasizedDecelerate)) +
            scaleIn(tween(MEDIUM, delayMillis = 60, easing = EmphasizedDecelerate), initialScale = 0.96f)
    val fadeThroughOut: ExitTransition = fadeOut(tween(SHORT, easing = EmphasizedAccelerate))

    /** Spec for `Modifier.animateItem()` placement in lazy lists. */
    val itemPlacement: FiniteAnimationSpec<IntOffset> = spring(dampingRatio = 0.85f, stiffness = 380f, visibilityThreshold = IntOffset(1, 1))
}

/** True when the visitor asked for reduced motion (Settings → Reduce motion): skip decorative animation. */
val LocalReduceMotion = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * Scales the element down while pressed (spring, draw-phase only, so the press never recomposes the content).
 */
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier = composed {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) pressedScale else 1f, NexusMotion.pressSpring(), label = "press")
    graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * A click target with spring press feedback instead of a ripple, optional haptic tick, and an accessibility role.
 * Used for cards, rows and custom buttons across the app so every tap feels the same.
 */
fun Modifier.nexusClickable(
    enabled: Boolean = true,
    role: Role = Role.Button,
    pressedScale: Float = 0.97f,
    haptic: Boolean = false,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    this
        .pressScale(interaction, pressedScale)
        .clickable(interaction, indication = null, enabled = enabled, onClickLabel = onClickLabel, role = role) {
            if (haptic) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}
