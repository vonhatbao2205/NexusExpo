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
import dev.chrisbanes.haze.glass.GlassDefaults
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
 *
 * Two Haze behaviours matter for the dark theme:
 * - `GlassStyle.regular` picks its light or dark response from the *system* night mode (`Configuration.uiMode`), not
 *   from the app theme. The app theme can be forced (Settings → Theme), so the appearance-dependent knobs are pinned
 *   to [NexusColors.isDark] below. Without that, a dark app on a phone in light mode gets the light white point
 *   (+0.55, i.e. 55 % towards white) and the chrome turns into washed-out grey.
 * - `backgroundColor` is composited *behind* the captured backdrop, so over an opaque map or sheet it never shows.
 *   The surface colour is carried by `tint`, which is mixed over the blurred content.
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
        // surfaceRaised: the same layer as the map sheet, so chrome does not change shade when it falls back
        shadowed.clip(shape).background(c.surfaceRaised.copy(alpha = 0.97f)).border(1.dp, if (c.isDark) c.line else c.line.copy(alpha = 0.6f), shape)
    } else {
        val style = remember(shape, c.isDark, strength) {
            GlassStyle.regular.then {
                if (c.isDark) {
                    // Haze's own dark response (GlassStyle.regularDark is internal)
                    specularIntensity(0.38f)
                    edgeShadow(Color.Black.copy(alpha = 0.32f))
                    ambientResponse(0.08f)
                    contrast(0.08f)
                    whitePoint(-0.22f)
                    chromaMultiplier(1.1f)
                } else {
                    specularIntensity(GlassDefaults.specularIntensity)
                    edgeShadow(GlassDefaults.edgeShadow)
                    ambientResponse(GlassDefaults.ambientResponse)
                    contrast(GlassDefaults.contrast)
                    whitePoint(GlassDefaults.whitePoint)
                    chromaMultiplier(GlassDefaults.chromaMultiplier)
                }
                shape(shape)
                // a strong blur keeps text behind the chrome from competing with its labels
                optics { copy(blurRadius = OpticalSizeValue.Fixed(28.dp)) }
                backgroundColor(
                    if (c.isDark) c.surfaceRaised.copy(alpha = 0.70f + 0.2f * (1f - strength))
                    else Color.White.copy(alpha = 0.68f + 0.2f * (1f - strength)),
                )
                // Dark: mostly the sheet colour, so the chrome stays dark over the light daytime map too.
                tint(
                    if (c.isDark) c.surfaceRaised.copy(alpha = 0.82f + 0.15f * (1f - strength))
                    else Color.White.copy(alpha = 0.30f),
                )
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
