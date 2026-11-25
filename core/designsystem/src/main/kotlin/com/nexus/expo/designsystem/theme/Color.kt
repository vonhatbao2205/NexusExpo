package com.nexus.expo.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Semantic colour roles of the NEXUS design system ("Paper" by day, "Night" after dark). */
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
)

val PaperColors = NexusColors(
    background = Color(0xFFF4F1EA),
    surface = Color(0xFFFFFFFF),
    surfaceRaised = Color(0xFFFFFDF8),
    surfaceMuted = Color(0xFFEDE8DE),
    ink = Color(0xFF101318),
    inkSoft = Color(0xFF4A5160),
    inkFaint = Color(0xFF8A909C),
    line = Color(0xFFE2DCD0),
    signal = Color(0xFF3B4BFF),
    onSignal = Color(0xFFFFFFFF),
    signalSoft = Color(0xFFE6E8FF),
    gold = Color(0xFFC08A3E),
    success = Color(0xFF1F9D55),
    warning = Color(0xFFE08A00),
    danger = Color(0xFFE5484D),
    live = Color(0xFFFF2E57),
    scrim = Color(0x66101318),
    isDark = false,
)

val NightColors = NexusColors(
    background = Color(0xFF0B0E16),
    surface = Color(0xFF141925),
    surfaceRaised = Color(0xFF1B2130),
    surfaceMuted = Color(0xFF232A3B),
    ink = Color(0xFFF2F4F8),
    inkSoft = Color(0xFFAEB6C6),
    inkFaint = Color(0xFF6E778A),
    line = Color(0xFF2A3244),
    signal = Color(0xFF8391FF),
    onSignal = Color(0xFF0B0E16),
    signalSoft = Color(0xFF242B52),
    gold = Color(0xFFE2B66A),
    success = Color(0xFF3CCB7F),
    warning = Color(0xFFFFB224),
    danger = Color(0xFFFF6369),
    live = Color(0xFFFF4D6D),
    scrim = Color(0x99000000),
    isDark = true,
)

val LocalNexusColors = staticCompositionLocalOf { PaperColors }

/** Parses "#RRGGBB" / "#AARRGGBB" (venue data) into a Compose colour. */
fun hexColor(hex: String, fallback: Color = Color.Gray): Color = runCatching {
    val v = hex.removePrefix("#").toLong(16)
    if (hex.length <= 7) Color(0xFF000000 or v) else Color(v)
}.getOrDefault(fallback)
