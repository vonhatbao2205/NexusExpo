package com.nexus.expo.model.venue

import kotlinx.serialization.Serializable

/** A point in **world space**: metres on the venue floor plan, +x east, +y south. */
@Serializable
data class Pt(val x: Float, val y: Float)

/** Axis-aligned rectangle in world metres. */
@Serializable
data class WorldRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun contains(x: Float, y: Float): Boolean = x in left..right && y in top..bottom

    fun intersects(other: WorldRect): Boolean =
        left <= other.right && other.left <= right && top <= other.bottom && other.top <= bottom

    fun inflate(by: Float) = WorldRect(left - by, top - by, right + by, bottom + by)

    companion object {
        fun of(points: List<Pt>): WorldRect {
            var l = Float.POSITIVE_INFINITY; var t = Float.POSITIVE_INFINITY
            var r = Float.NEGATIVE_INFINITY; var b = Float.NEGATIVE_INFINITY
            for (p in points) {
                if (p.x < l) l = p.x; if (p.x > r) r = p.x
                if (p.y < t) t = p.y; if (p.y > b) b = p.y
            }
            return WorldRect(l, t, r, b)
        }
    }
}
