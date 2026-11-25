package com.nexus.expo.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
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
    val card = RoundedCornerShape(20.dp)
    val cardSmall = RoundedCornerShape(14.dp)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val chip = RoundedCornerShape(12.dp)
}

object NexusTheme {
    val colors: NexusColors @Composable get() = LocalNexusColors.current
    val type: NexusType @Composable get() = LocalNexusType.current
    val spacing: NexusSpacing @Composable get() = LocalNexusSpacing.current
}

@Composable
fun NexusTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) NightColors else PaperColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.signal, onPrimary = colors.onSignal, primaryContainer = colors.signalSoft,
            secondary = colors.gold, background = colors.background, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink, surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkSoft, outline = colors.line, outlineVariant = colors.line,
            error = colors.danger, surfaceContainer = colors.surfaceRaised, surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerLow = colors.surface, inverseSurface = colors.ink, inverseOnSurface = colors.background,
        )
    } else {
        lightColorScheme(
            primary = colors.signal, onPrimary = colors.onSignal, primaryContainer = colors.signalSoft,
            secondary = colors.gold, background = colors.background, onBackground = colors.ink,
            surface = colors.surface, onSurface = colors.ink, surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkSoft, outline = colors.line, outlineVariant = colors.line,
            error = colors.danger, surfaceContainer = colors.surfaceRaised, surfaceContainerHigh = colors.surfaceRaised,
            surfaceContainerLow = colors.surface, inverseSurface = colors.ink, inverseOnSurface = colors.background,
        )
    }
    CompositionLocalProvider(
        LocalNexusColors provides colors,
        LocalNexusType provides DefaultNexusType,
        LocalNexusSpacing provides NexusSpacing(),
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
