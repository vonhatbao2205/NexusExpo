package com.nexus.expo.designsystem.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * The Haze state whose `hazeSource` sits behind the app's floating chrome (tab bar, map controls). Screens that draw
 * under floating chrome mark their content with `Modifier.hazeSource(LocalHazeState.current)`; chrome reads it with
 * [nexusGlass]. `null` means "no backdrop available" and glass falls back to a solid surface.
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Height of floating chrome over the bottom of the screen (the glass tab bar plus its margins and the system
 * navigation bar). Scrolling content adds it to its bottom content padding so the last item can scroll clear of it.
 */
val LocalBottomChromeInset = compositionLocalOf { 0.dp }

/** Glass needs RenderEffect (Android 12+); older devices get the solid fallback so text stays legible. */
val GlassSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Frosted "Nexus glass": the content behind [state] is refracted and blurred (Haze 2.1 Glass), tinted with the
 * surface colour, rimmed with a light hairline and lifted by a soft shadow. Falls back to a near-opaque surface when
 * there is no backdrop or the platform cannot blur.
 */
fun Modifier.nexusGlass(
    state: HazeState?,
    shape: RoundedCornerShape,
    elevation: Elevation = Elevation.Medium,
    strength: Float = 1f,
): Modifier = composed {
    val c = NexusTheme.colors
    val rim = if (c.isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.75f)
    val shadowed = this.nexusShadow(if (c.isDark) Elevation.None else elevation, shape)
    if (state == null || !GlassSupported) {
        shadowed.clip(shape).background(c.surface.copy(alpha = 0.97f)).border(1.dp, if (c.isDark) c.line else c.line.copy(alpha = 0.6f), shape)
    } else {
        val style = remember(shape, c.isDark, strength) {
            GlassStyle.regular.then {
                shape(shape)
                // a strong blur keeps text behind the chrome from competing with its labels
                optics { copy(blurRadius = OpticalSizeValue.Fixed(28.dp)) }
                backgroundColor(
                    if (c.isDark) c.surfaceRaised.copy(alpha = 0.70f + 0.2f * (1f - strength))
                    else Color.White.copy(alpha = 0.68f + 0.2f * (1f - strength)),
                )
                tint(if (c.isDark) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.30f))
            }
        }
        shadowed
            .hazeGlass(HazeInput.Sources(state), style)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(rim, rim.copy(alpha = rim.alpha * 0.25f))),
                shape,
            )
    }
}

/** A box rendered as [nexusGlass] over [LocalHazeState]. */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = NexusShapes.card,
    elevation: Elevation = Elevation.Medium,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.nexusGlass(LocalHazeState.current, shape, elevation), content = content)
}

/** Standard height of the floating glass tab bar, used to compute [LocalBottomChromeInset]. */
val FloatingTabBarHeight: Dp = 64.dp
