package com.nexus.expo.feature.map.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nexus.expo.model.venue.DecorKind

/**
 * Colours of the map. Day ("paper model") and night ("Night at NEXUS") palettes are blended with a
 * single factor so the time slider can fade the whole venue from day into the evening programme.
 */
data class MapPalette(
    val backdrop: Color,
    val site: Color,
    val lawn: Color,
    val water: Color,
    val plaza: Color,
    val corridor: Color,
    val floor: Color,
    val gamingFloor: Color,
    val bridge: Color,
    val ring: Color,
    val ringSide: Color,
    val track: Color,
    val trackLine: Color,
    val tree: Color,
    val treeShadow: Color,
    val shadow: Color,
    val outline: Color,
    val closed: Color,
    val label: Color,
    val labelHalo: Color,
    val service: Color,
    val atrium: Color,
    val screen: Color,
) {
    fun ground(kind: DecorKind): Color = when (kind) {
        DecorKind.SITE -> site
        DecorKind.LAWN -> lawn
        DecorKind.WATER -> water
        DecorKind.PLAZA -> plaza
        DecorKind.CORRIDOR -> corridor
        DecorKind.FLOOR -> floor
        DecorKind.BRIDGE -> bridge
        DecorKind.ROOF -> atrium
        else -> plaza
    }

    companion object {
        val Day = MapPalette(
            backdrop = Color(0xFFE9E4D9), site = Color(0xFFEDE8DD), lawn = Color(0xFFCFE2B9), water = Color(0xFFA9CFEA),
            plaza = Color(0xFFE7E0D2), corridor = Color(0xFFDDD5C5), floor = Color(0xFFFBF9F4), gamingFloor = Color(0xFF24203A),
            bridge = Color(0xFFF1ECE2), ring = Color(0xFFCB9A55), ringSide = Color(0xFF9C6E31), track = Color(0xFF3E434E),
            trackLine = Color(0xFFF4F1EA), tree = Color(0xFF6FA866), treeShadow = Color(0x33203018), shadow = Color(0x2A1C1A16),
            outline = Color(0xFFFFFFFF), closed = Color(0xFFD9D4CB), label = Color(0xFF101318), labelHalo = Color(0xE6FFFFFF),
            service = Color(0xFF2B303B), atrium = Color(0xFFD3C8B5), screen = Color(0xFF101318),
        )
        val Night = MapPalette(
            backdrop = Color(0xFF070A12), site = Color(0xFF0D121D), lawn = Color(0xFF12241E), water = Color(0xFF0C2340),
            plaza = Color(0xFF161C2A), corridor = Color(0xFF1B2232), floor = Color(0xFF141A27), gamingFloor = Color(0xFF120F22),
            bridge = Color(0xFF1A2131), ring = Color(0xFFE9B868), ringSide = Color(0xFF8A5E22), track = Color(0xFF0A0C12),
            trackLine = Color(0xFF59F3E6), tree = Color(0xFF1F4A33), treeShadow = Color(0x55000000), shadow = Color(0x66000000),
            outline = Color(0xFF2E3850), closed = Color(0xFF232A3A), label = Color(0xFFF2F4F8), labelHalo = Color(0xCC070A12),
            service = Color(0xFF39445C), atrium = Color(0xFF26304A), screen = Color(0xFF6EE7FF),
        )

        fun blend(t: Float): MapPalette {
            if (t <= 0f) return Day
            if (t >= 1f) return Night
            fun c(a: Color, b: Color) = lerp(a, b, t)
            val d = Day; val n = Night
            return MapPalette(
                c(d.backdrop, n.backdrop), c(d.site, n.site), c(d.lawn, n.lawn), c(d.water, n.water), c(d.plaza, n.plaza),
                c(d.corridor, n.corridor), c(d.floor, n.floor), c(d.gamingFloor, n.gamingFloor), c(d.bridge, n.bridge),
                c(d.ring, n.ring), c(d.ringSide, n.ringSide), c(d.track, n.track), c(d.trackLine, n.trackLine), c(d.tree, n.tree),
                c(d.treeShadow, n.treeShadow), c(d.shadow, n.shadow), c(d.outline, n.outline), c(d.closed, n.closed),
                c(d.label, n.label), c(d.labelHalo, n.labelHalo), c(d.service, n.service), c(d.atrium, n.atrium), c(d.screen, n.screen),
            )
        }
    }
}

/** Multiplies the RGB channels (keeps alpha) — used for side-face shading. */
fun Color.shade(f: Float): Color =
    if (f >= 1f) lerp(this, Color.White, (f - 1f).coerceAtMost(1f))
    else Color(red * f, green * f, blue * f, alpha)
