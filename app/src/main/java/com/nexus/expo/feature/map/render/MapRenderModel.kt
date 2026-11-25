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

    init {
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
            favorite[i] = f?.favorite ?: false
            registered[i] = f?.registered ?: false
            val service = o.kind == ObjectKind.SERVICE
            val base = if (service) Color(0xFF39404E) else z
            val dayTop = when (st) {
                ObjectStatus.OPEN -> lerp(base, Color.White, if (service) 0.08f else 0.28f)
                ObjectStatus.LIMITED -> lerp(base, Color.White, 0.42f)
                ObjectStatus.FULL -> lerp(lerp(base, Color(0xFF8E8A84), 0.62f), Color.White, 0.18f)
                ObjectStatus.CLOSED -> Color(0xFFDAD5CC)
            }
            val nightTop = when (st) {
                ObjectStatus.OPEN -> lerp(base, Color.White, 0.12f)
                ObjectStatus.LIMITED -> lerp(base, Color(0xFF1A1F2E), 0.25f)
                ObjectStatus.FULL -> lerp(base, Color(0xFF1A1F2E), 0.65f)
                ObjectStatus.CLOSED -> Color(0xFF222838)
            }
            var t = lerp(dayTop, nightTop, night)
            if (i == selectedIndex) t = lerp(base, Color.White, 0.06f)
            top[i] = t
            side[i] = if (st == ObjectStatus.CLOSED) lerp(Color(0xFFB9B3A8), Color(0xFF181D2A), night) else lerp(base, Color.Black, 0.08f + night * 0.35f)
            alpha[i] = when {
                i == selectedIndex -> 1f
                !matches[i] -> 0.16f
                st == ObjectStatus.CLOSED -> 0.78f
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
