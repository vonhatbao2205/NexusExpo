package com.nexus.expo.feature.map.render

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.nexus.expo.designsystem.theme.hexColor
import com.nexus.expo.feature.map.ObjectFacts
import com.nexus.expo.feature.map.ObjectStatus
import com.nexus.expo.mapengine.SceneModel
import com.nexus.expo.model.routing.RoutePoint
import com.nexus.expo.model.venue.ObjectKind

/**
 * Per-object appearance for one level, precomputed whenever the visual state changes (selection, filter,
 * plan, status, time of day) so that drawing a frame only reads arrays — no lookups, no allocation.
 *
 * Colour language: exhibitor stands wear their brand: a pastel roof in the brand colour carrying the logo and a
 * fascia band (see [BoothDressing]) on zone-coloured walls, so the district still reads from the walls and the floor
 * while each roof says who is there;
 * pavilions and stages get progressively deeper tints because they are landmarks, services are light neutral
 * blocks that carry a coloured icon badge, and the selected object turns fully saturated.
 */
class MapRenderModel(
    val model: SceneModel,
    facts: Map<String, ObjectFacts>,
    val selectedIndex: Int,
    val filterActive: Boolean,
    night: Float,
    val route: List<List<RoutePoint>>,
) {
    private val n = model.objects.size
    val top = Array(n) { Color.Unspecified }
    val side = Array(n) { Color.Unspecified }
    val zone = Array(n) { Color.Unspecified }
    /** Badge colour for services, zone colour otherwise. */
    val accent = Array(n) { Color.Unspecified }
    val alpha = FloatArray(n) { 1f }
    val status = Array(n) { ObjectStatus.OPEN }
    val matches = BooleanArray(n) { true }
    val planOrder = IntArray(n)
    val live = BooleanArray(n)
    val favorite = BooleanArray(n)
    val registered = BooleanArray(n)
    /** Height multiplier fed to the projection: closed booths sink, filtered-out objects flatten. */
    val heightFactor = FloatArray(n) { 1f }

    val zoneColors: Map<String, Color> = model.venue.zones.associate { it.id to hexColor(it.color) }

    /** True when at least one hall or stage of this level hosts a session right now (drives the live pulse). */
    var anyLive = false
        private set

    init {
        val palette = MapPalette.blend(night)
        val dim = lerp(Color(0xFFB9BFCC), Color(0xFF2A3042), night)
        for (i in 0 until n) {
            val o = model.objects[i]
            val f = facts[o.id]
            val z = zoneColors[o.zoneId] ?: Color.Gray
            zone[i] = z
            val st = f?.status ?: ObjectStatus.OPEN
            status[i] = st
            matches[i] = f?.matches ?: true
            planOrder[i] = f?.planOrder ?: 0
            live[i] = f?.live != null
            if (live[i] && (o.kind == ObjectKind.HALL || o.kind == ObjectKind.STAGE)) anyLive = true
            favorite[i] = f?.favorite ?: false
            registered[i] = f?.registered ?: false
            val service = o.kind == ObjectKind.SERVICE
            accent[i] = if (service) MapPalette.serviceAccent(o.serviceType) else z
            // how much of the zone colour shows on the top face: stands < pavilions < stages
            val brand = o.exhibitorId?.let { model.venue.exhibitorById[it]?.brandColor }?.let(::hexColor)
            val tint = when (o.kind) {
                ObjectKind.BOOTH -> if (brand != null) 0.30f else 0.42f
                ObjectKind.PAVILION -> if (brand != null) 0.40f else 0.56f
                ObjectKind.HALL, ObjectKind.STAGE -> 0.72f
                ObjectKind.MEETING_ROOM -> 0.38f
                ObjectKind.SERVICE -> 0f
            }
            val roofHue = brand ?: z
            val dayOpen = if (service) palette.serviceTop else lerp(Color.White, roofHue, tint)
            val nightOpen = if (service) palette.serviceTop else lerp(Color(0xFF11141D), roofHue, 0.30f + tint * 0.6f)
            val open = lerp(dayOpen, nightOpen, night)
            var t = when (st) {
                ObjectStatus.OPEN, ObjectStatus.LIMITED -> open
                ObjectStatus.FULL -> lerp(open, dim, 0.55f)
                ObjectStatus.CLOSED -> palette.closedTop
            }
            var s = when {
                st == ObjectStatus.CLOSED -> palette.closedSide
                service -> palette.serviceSide
                else -> lerp(lerp(z, Color.White, 0.10f), lerp(z, Color.Black, 0.45f), night)
            }
            if (st == ObjectStatus.FULL && !service) s = lerp(s, dim, 0.5f)
            if (i == selectedIndex) {
                t = if (service) lerp(palette.serviceTop, accent[i], 0.35f) else lerp(z, Color.White, 0.10f)
                s = if (service) lerp(palette.serviceSide, accent[i], 0.45f) else lerp(z, Color.Black, 0.18f)
            }
            top[i] = t
            side[i] = s
            alpha[i] = when {
                i == selectedIndex -> 1f
                !matches[i] -> 0.22f
                st == ObjectStatus.CLOSED -> 0.85f
                else -> 1f
            }
            heightFactor[i] = when {
                i == selectedIndex -> 1f
                filterActive && !matches[i] -> 0.04f
                st == ObjectStatus.CLOSED && !service -> 0.45f
                else -> 1f
            }
        }
    }
}
