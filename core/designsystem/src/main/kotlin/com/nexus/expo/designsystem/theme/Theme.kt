package com.nexus.expo.designsystem.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class NexusSpacing(
    val xxs: Dp = 2.dp, val xs: Dp = 4.dp, val s: Dp = 8.dp, val m: Dp = 12.dp,
    val l: Dp = 16.dp, val xl: Dp = 20.dp, val xxl: Dp = 28.dp, val xxxl: Dp = 40.dp,
)

val LocalNexusSpacing = staticCompositionLocalOf { NexusSpacing() }

object NexusShapes {
    val pill = RoundedCornerShape(percent = 50)
    val card = RoundedCornerShape(22.dp)
    val cardSmall = RoundedCornerShape(16.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val chip = RoundedCornerShape(10.dp)
    val field = RoundedCornerShape(16.dp)
}

/** Elevation levels. Light theme lifts surfaces with soft, tinted shadows; dark theme separates them with hairlines. */
enum class Elevation(val blur: Dp) { None(0.dp), Low(6.dp), Medium(14.dp), High(24.dp) }

/**
 * Soft shadow (light theme) or hairline border (dark theme) for a surface of [shape].
 * Apply before `clip`/`background`.
 */
fun Modifier.nexusShadow(level: Elevation, shape: Shape): Modifier = composed {
    val c = NexusTheme.colors
    when {
        level == Elevation.None -> this
        c.isDark -> this.border(1.dp, c.line, shape)
        else -> this.shadow(
            elevation = level.blur, shape = shape, clip = false,
            ambientColor = c.shadow.copy(alpha = 0.10f), spotColor = c.shadow.copy(alpha = 0.16f),
        )
    }
}

object NexusTheme {
    val colors: NexusColors @Composable get() = LocalNexusColors.current
    val type: NexusType @Composable get() = LocalNexusType.current
    val spacing: NexusSpacing @Composable get() = LocalNexusSpacing.current
}

@Composable
fun NexusTheme(darkTheme: Boolean, reduceMotion: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (darkTheme) NightColors else PaperColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.signal, onPrimary = colors.onSignal, primaryContainer = colors.signalSoft, onPrimaryContainer = colors.signal,
            secondary = colors.accent, tertiary = colors.gold, background = colors.background, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink, surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkSoft, outline = colors.lineStrong, outlineVariant = colors.line,
            error = colors.danger, surfaceContainerLowest = colors.background, surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surfaceRaised, surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceMuted, inverseSurface = colors.ink, inverseOnSurface = colors.background,
            scrim = colors.scrim,
        )
    } else {
        lightColorScheme(
            primary = colors.signal, onPrimary = colors.onSignal, primaryContainer = colors.signalSoft, onPrimaryContainer = colors.signal,
            secondary = colors.accent, tertiary = colors.gold, background = colors.background, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink, surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkSoft, outline = colors.lineStrong, outlineVariant = colors.line,
            error = colors.danger, surfaceContainerLowest = colors.surface, surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surfaceRaised, surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerHighest = colors.surfaceMuted, inverseSurface = colors.ink, inverseOnSurface = colors.background,
            scrim = colors.scrim,
        )
    }
    CompositionLocalProvider(
        LocalNexusColors provides colors,
        LocalNexusType provides DefaultNexusType,
        LocalNexusSpacing provides NexusSpacing(),
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = materialTypography(DefaultNexusType),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content,
        )
    }
}
