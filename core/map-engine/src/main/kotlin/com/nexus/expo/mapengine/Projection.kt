package com.nexus.expo.mapengine

import kotlin.math.cos
import kotlin.math.sin

/**
 * World → scene projection.
 *
 * *World space* is the venue floor plan in metres (x east, y south, z up).
 * *Scene space* is the 2D plane the canvas draws before the camera (pan/zoom) is applied.
 *
 * The projection rotates the plan by [rotationDeg] around ([pivotX], [pivotY]), then tilts it
 * away from the viewer by [tiltDeg]:
 * ```
 * dx = x - pivotX,  dy = y - pivotY
 * xr = dx·cosφ - dy·sinφ
 * yr = dx·sinφ + dy·cosφ
 * scene.x = pivotX + xr
 * scene.y = pivotY + yr·cosθ - z·sinθ·heightScale
 * ```
 * With θ = 0 this is the flat 2D plan; with θ ≈ 50° it becomes the 2.5D "architectural model".
 */
class Projection(
    val tiltDeg: Float,
    val rotationDeg: Float,
    val pivotX: Float,
    val pivotY: Float,
    val heightScale: Float = 1f,
) {
    private val phi = Math.toRadians(rotationDeg.toDouble())
    private val theta = Math.toRadians(tiltDeg.toDouble())
    val cosPhi = cos(phi).toFloat()
    val sinPhi = sin(phi).toFloat()
    val cosTilt = cos(theta).toFloat()
    val sinTilt = sin(theta).toFloat()

    /** True when side faces are visible (any tilt above a hair). */
    val isTilted: Boolean get() = tiltDeg > 0.5f

    fun sceneX(x: Float, y: Float): Float = pivotX + (x - pivotX) * cosPhi - (y - pivotY) * sinPhi

    fun sceneY(x: Float, y: Float, z: Float = 0f): Float {
        val yr = (x - pivotX) * sinPhi + (y - pivotY) * cosPhi
        return pivotY + yr * cosTilt - z * sinTilt * heightScale
    }

    /** Rotated (but not tilted) y — the depth key used for painter's-algorithm ordering. */
    fun depth(x: Float, y: Float): Float = (x - pivotX) * sinPhi + (y - pivotY) * cosPhi

    /** Inverse of the projection for points on the floor (z = 0). Writes world x,y into [out]. */
    fun unprojectFloor(sceneX: Float, sceneY: Float, out: FloatArray) {
        val xr = sceneX - pivotX
        val yr = (sceneY - pivotY) / cosTilt
        out[0] = pivotX + xr * cosPhi + yr * sinPhi
        out[1] = pivotY - xr * sinPhi + yr * cosPhi
    }

    /** Rotates a world-space direction into scene space (no tilt). */
    fun rotateNormalY(nx: Float, ny: Float): Float = nx * sinPhi + ny * cosPhi
    fun rotateNormalX(nx: Float, ny: Float): Float = nx * cosPhi - ny * sinPhi

    fun sameAs(other: Projection?): Boolean =
        other != null && other.tiltDeg == tiltDeg && other.rotationDeg == rotationDeg &&
            other.pivotX == pivotX && other.pivotY == pivotY && other.heightScale == heightScale

    companion object {
        const val ISO_TILT_DEG = 52f
        const val ISO_ROTATION_DEG = -14f

        /** Interpolates between the flat plan (t = 0) and the 2.5D model (t = 1). */
        fun blend(t: Float, pivotX: Float, pivotY: Float): Projection =
            Projection(ISO_TILT_DEG * t, ISO_ROTATION_DEG * t, pivotX, pivotY, heightScale = 1f)
    }
}
