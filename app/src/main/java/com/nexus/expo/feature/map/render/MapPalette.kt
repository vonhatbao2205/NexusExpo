package com.nexus.expo.feature.map.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nexus.expo.model.venue.ServiceType

/**
 * Colours of the map, matched to design language v2 (cool neutral surfaces, brand primary #4353FF).
 * The day plan is a calm light plate where walkways are the brightest surface and halls are white with a faint
 * zone tint; the night plan ("Night at NEXUS", from 18:30) is the same hierarchy on ink. Both are blended with a
 * single factor so the time slider fades the whole venue. Zone colours are data and stay untouched.
 */
data class MapPalette(
    val backdrop: Color,
    val site: Color,
    val siteEdge: Color,
    val walkway: Color,
    val walkwayEdge: Color,
    val plaza: Color,
    val floor: Color,
    val gamingFloor: Color,
    val deck: Color,
    val bridge: Color,
    val ring: Color,
    val ringSide: Color,
    val lawn: Color,
    val water: Color,
    val planter: Color,
    val planterEdge: Color,
    val track: Color,
    val trackLine: Color,
    val roofLine: Color,
    val screen: Color,
    val shadow: Color,
    val topEdge: Color,
    val outline: Color,
    val label: Color,
    val labelSoft: Color,
    val chip: Color,
    val serviceTop: Color,
    val serviceSide: Color,
    val closedTop: Color,
    val closedSide: Color,
    val primary: Color,
    val routeCasing: Color,
    val glass: Color,
    val glassGlint: Color,
) {
    companion object {
        val Day = MapPalette(
            backdrop = Color(0xFFE7EAF1), site = Color(0xFFF1F3F8), siteEdge = Color(0xFFDCE0E9),
            walkway = Color(0xFFFFFFFF), walkwayEdge = Color(0xFFE3E6EE), plaza = Color(0xFFE9ECF3),
            floor = Color(0xFFFFFFFF), gamingFloor = Color(0xFF2B2742), deck = Color(0xFFF7F8FB), bridge = Color(0xFFF6F0E4),
            ring = Color(0xFFD9B37C), ringSide = Color(0xFFAD8048), lawn = Color(0xFFD5EACB), water = Color(0xFFB8DAF3),
            planter = Color(0xFFB3D9A6), planterEdge = Color(0xFF8DBF7F), track = Color(0xFF3F4452), trackLine = Color(0xFFF5F6FA),
            roofLine = Color(0xFFD5DAE4), screen = Color(0xFF0D1220), shadow = Color(0xFF1B2240),
            topEdge = Color(0xB3FFFFFF), outline = Color(0xFFC9CFDB), label = Color(0xFF0D1220), labelSoft = Color(0xFF4A5367),
            chip = Color(0xFFFFFFFF), serviceTop = Color(0xFFE6E9F1), serviceSide = Color(0xFFC3CAD8),
            closedTop = Color(0xFFE6E8EE), closedSide = Color(0xFFC9CDD6), primary = Color(0xFF4353FF), routeCasing = Color(0xFFFFFFFF),
            glass = Color(0xFF528BA5), glassGlint = Color(0xFFEAFBFF),
        )
        val Night = MapPalette(
            backdrop = Color(0xFF07090F), site = Color(0xFF0D1018), siteEdge = Color(0xFF1C2130),
            walkway = Color(0xFF161A25), walkwayEdge = Color(0xFF222838), plaza = Color(0xFF121621),
            floor = Color(0xFF11141D), gamingFloor = Color(0xFF15122A), deck = Color(0xFF141824), bridge = Color(0xFF1D1A16),
            ring = Color(0xFFE6B36A), ringSide = Color(0xFF8C5F26), lawn = Color(0xFF16291F), water = Color(0xFF0E2541),
            planter = Color(0xFF1E3A2A), planterEdge = Color(0xFF2E5A40), track = Color(0xFF07080C), trackLine = Color(0xFF5BE7DC),
            roofLine = Color(0xFF242A3A), screen = Color(0xFF7DE3FF), shadow = Color(0xFF000000),
            topEdge = Color(0x33FFFFFF), outline = Color(0xFF2C3346), label = Color(0xFFF3F5FA), labelSoft = Color(0xFFA9B1C4),
            chip = Color(0xFF171B26), serviceTop = Color(0xFF262C3C), serviceSide = Color(0xFF181C28),
            closedTop = Color(0xFF1C2130), closedSide = Color(0xFF131722), primary = Color(0xFF7C88FF), routeCasing = Color(0xFF0D1018),
            glass = Color(0xFF396984), glassGlint = Color(0xFF8DD8EA),
        )

        fun blend(t: Float): MapPalette {
            if (t <= 0f) return Day
            if (t >= 1f) return Night
            fun c(a: Color, b: Color) = lerp(a, b, t)
            val d = Day
            val n = Night
            return MapPalette(
                c(d.backdrop, n.backdrop), c(d.site, n.site), c(d.siteEdge, n.siteEdge), c(d.walkway, n.walkway),
                c(d.walkwayEdge, n.walkwayEdge), c(d.plaza, n.plaza), c(d.floor, n.floor), c(d.gamingFloor, n.gamingFloor),
                c(d.deck, n.deck), c(d.bridge, n.bridge), c(d.ring, n.ring), c(d.ringSide, n.ringSide), c(d.lawn, n.lawn),
                c(d.water, n.water), c(d.planter, n.planter), c(d.planterEdge, n.planterEdge), c(d.track, n.track),
                c(d.trackLine, n.trackLine), c(d.roofLine, n.roofLine), c(d.screen, n.screen), c(d.shadow, n.shadow),
                c(d.topEdge, n.topEdge), c(d.outline, n.outline), c(d.label, n.label), c(d.labelSoft, n.labelSoft),
                c(d.chip, n.chip), c(d.serviceTop, n.serviceTop), c(d.serviceSide, n.serviceSide),
                c(d.closedTop, n.closedTop), c(d.closedSide, n.closedSide), c(d.primary, n.primary), c(d.routeCasing, n.routeCasing),
                c(d.glass, n.glass), c(d.glassGlint, n.glassGlint),
            )
        }

        /** Badge colour of a service icon, so visitors can scan for food, restrooms or first aid at a glance. */
        fun serviceAccent(type: ServiceType?): Color = when (type) {
            ServiceType.FOOD -> Color(0xFFF07A1A)
            ServiceType.RESTROOM -> Color(0xFF2F7BEA)
            ServiceType.FIRST_AID -> Color(0xFFE5484D)
            ServiceType.LOUNGE -> Color(0xFF8B5CF6)
            ServiceType.CHARGING -> Color(0xFF12A150)
            ServiceType.ENTRANCE -> Color(0xFF0D1220)
            ServiceType.ELEVATOR, ServiceType.ESCALATOR -> Color(0xFF4A5367)
            ServiceType.CLOAKROOM -> Color(0xFF0E9AA7)
            ServiceType.INFO, null -> Color(0xFF4353FF)
        }
    }
}

/** Multiplies the RGB channels (keeps alpha) — used for side-face shading; values above 1 lighten. */
fun Color.shade(f: Float): Color =
    if (f >= 1f) lerp(this, Color.White, (f - 1f).coerceAtMost(1f))
    else Color(red * f, green * f, blue * f, alpha)
