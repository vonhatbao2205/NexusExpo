package com.nexus.expo.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Semantic colour roles of the NEXUS design system v2.
 *
 * Light ("Daylight") uses cool neutrals with white surfaces lifted by soft shadows; dark ("Night") uses deep blue-black
 * layers separated by hairlines. Interactive emphasis comes from [signal] (Nexus blue) and its tint [signalSoft];
 * [ink] is kept for high-contrast neutral actions. [auroraStart]..[auroraEnd] is the brand gradient, used sparingly
 * (badge, hero cards, onboarding).
 */
@Immutable
data class NexusColors(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceMuted: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val line: Color,
    val signal: Color,
    val onSignal: Color,
    val signalSoft: Color,
    val gold: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val live: Color,
    val scrim: Color,
    val isDark: Boolean,
    /** Stronger hairline for outlined controls. */
    val lineStrong: Color = line,
    /** Secondary brand accent (violet). */
    val accent: Color = signal,
    /** Brand gradient stops. */
    val auroraStart: Color = signal,
    val auroraMid: Color = accent,
    val auroraEnd: Color = live,
    /** Colour of drop shadows (ambient + spot use it at low alpha). */
    val shadow: Color = Color.Black,
    /** Text/icon colour on top of [ink] fills. */
    val onInk: Color = background,
) {
    /** Diagonal brand gradient. */
    val aurora: Brush get() = Brush.linearGradient(listOf(auroraStart, auroraMid, auroraEnd))
}

val PaperColors = NexusColors(
    background = Color(0xFFF5F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFEEF0F6),
    ink = Color(0xFF0D1220),
    inkSoft = Color(0xFF4A5367),
    inkFaint = Color(0xFF8A93A8),
    line = Color(0xFFE3E6EE),
    signal = Color(0xFF4353FF),
    onSignal = Color(0xFFFFFFFF),
    signalSoft = Color(0xFFE9EBFF),
    gold = Color(0xFFC88A2E),
    success = Color(0xFF12A150),
    warning = Color(0xFFE38B00),
    danger = Color(0xFFE5484D),
    live = Color(0xFFFF2E63),
    scrim = Color(0x660D1220),
    isDark = false,
    lineStrong = Color(0xFFD3D8E3),
    accent = Color(0xFF8B5CF6),
    auroraStart = Color(0xFF4353FF),
    auroraMid = Color(0xFF8B5CF6),
    auroraEnd = Color(0xFFEC4899),
    shadow = Color(0xFF1B2240),
    onInk = Color(0xFFFFFFFF),
)

val NightColors = NexusColors(
    background = Color(0xFF090B12),
    surface = Color(0xFF11141D),
    surfaceRaised = Color(0xFF171B26),
    surfaceMuted = Color(0xFF1E2331),
    ink = Color(0xFFF3F5FA),
    inkSoft = Color(0xFFA9B1C4),
    inkFaint = Color(0xFF6B748A),
    line = Color(0xFF252B3A),
    signal = Color(0xFF7C88FF),
    onSignal = Color(0xFF090B12),
    signalSoft = Color(0xFF1F2547),
    gold = Color(0xFFE6B56A),
    success = Color(0xFF3DD68C),
    warning = Color(0xFFFFB224),
    danger = Color(0xFFFF6369),
    live = Color(0xFFFF4D7A),
    scrim = Color(0x99000000),
    isDark = true,
    lineStrong = Color(0xFF323A4D),
    accent = Color(0xFFA78BFA),
    auroraStart = Color(0xFF5B6BFF),
    auroraMid = Color(0xFF9B6BFA),
    auroraEnd = Color(0xFFF0609E),
    shadow = Color(0xFF000000),
    onInk = Color(0xFF090B12),
)

val LocalNexusColors = staticCompositionLocalOf { PaperColors }

/** Parses "#RRGGBB" / "#AARRGGBB" (venue data) into a Compose colour. */
fun hexColor(hex: String, fallback: Color = Color.Gray): Color = runCatching {
    val v = hex.removePrefix("#").toLong(16)
    if (hex.length <= 7) Color(0xFF000000 or v) else Color(v)
}.getOrDefault(fallback)
