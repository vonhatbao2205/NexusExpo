package com.nexus.expo.mapengine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraTest {
    private val viewport = Viewport(240f, 260f, insetLeft = 10f, insetTop = 20f, insetRight = 30f, insetBottom = 40f)
    private val content = SceneRect(-40f, 20f, 60f, 120f)

    @Test fun screenTransformRoundTrips() {
        val camera = Camera(3.25f, -120f, 73f)
        assertEquals(-83.7f, camera.toSceneX(camera.toScreenX(-83.7f)), 1e-3f)
        assertEquals(54.2f, camera.toSceneY(camera.toScreenY(54.2f)), 1e-3f)
    }

    @Test fun zoomPreservesFocusEvenAtLimits() {
        val camera = Camera(2f, -49f, 88f)
        val focusX = 73.5f
        val focusY = 27.25f
        val limits = ZoomLimits(1f, 8f)
        for ((factor, expected) in listOf(0.01f to 1f, 1.75f to 3.5f, 30f to 8f)) {
            val zoomed = camera.zoomAround(focusX, focusY, factor, limits)
            assertEquals(expected, zoomed.scale, 1e-5f)
            assertEquals(camera.toSceneX(focusX), zoomed.toSceneX(focusX), 1e-3f)
            assertEquals(camera.toSceneY(focusY), zoomed.toSceneY(focusY), 1e-3f)
        }
    }

    @Test fun interpolationHitsBothEndsAndMovesTheAnchoredPointInAStraightLine() {
        val from = Camera(2f, -40f, 30f)
        val to = Camera(6.5f, -900f, -410f)
        val ax = viewport.visibleCenterX
        val ay = viewport.visibleCenterY
        for (hop in listOf(0f, 0.3f)) {
            val start = from.interpolate(to, 0f, ax, ay, hop)
            val end = from.interpolate(to, 1f, ax, ay, hop)
            assertEquals(from.scale, start.scale, 1e-4f)
            assertEquals(from.offsetX, start.offsetX, 1e-2f)
            assertEquals(to.scale, end.scale, 1e-4f)
            assertEquals(to.offsetY, end.offsetY, 1e-2f)
            val mid = from.interpolate(to, 0.5f, ax, ay, hop)
            assertEquals((from.toSceneX(ax) + to.toSceneX(ax)) / 2f, mid.toSceneX(ax), 1e-3f)
            assertEquals((from.toSceneY(ay) + to.toSceneY(ay)) / 2f, mid.toSceneY(ay), 1e-3f)
        }
        val plain = from.interpolate(to, 0.5f, ax, ay)
        val hopped = from.interpolate(to, 0.5f, ax, ay, hop = 0.3f)
        assertEquals(plain.scale * 0.7f, hopped.scale, 1e-4f)
    }

    @Test fun fitCentersTallAndWideContentInsideInsetViewport() {
        val padding = 13f
        for (rect in listOf(SceneRect(-100f, 30f, 200f, 110f), SceneRect(85f, -60f, 110f, 130f))) {
            val camera = Camera.fit(rect, viewport, padding)
            assertEquals(110f, camera.toScreenX(rect.centerX), 1e-3f)
            assertEquals(120f, camera.toScreenY(rect.centerY), 1e-3f)
            assertTrue(camera.toScreenX(rect.left) >= viewport.insetLeft + padding - 1e-3f)
            assertTrue(camera.toScreenY(rect.top) >= viewport.insetTop + padding - 1e-3f)
            assertTrue(camera.toScreenX(rect.right) <= viewport.width - viewport.insetRight - padding + 1e-3f)
            assertTrue(camera.toScreenY(rect.bottom) <= viewport.height - viewport.insetBottom - padding + 1e-3f)
        }
    }

    @Test fun clampKeepsScaleWithinLimitsAndViewportCenterOnMap() {
        val limits = CameraBounds.zoomLimits(content, viewport, 1f)
        for ((scale, expected) in listOf(0.001f to limits.min, 1000f to limits.max)) {
            for (dx in listOf(-1e6f, 1e6f)) for (dy in listOf(-1e6f, 1e6f)) {
                val camera = CameraBounds.clamp(Camera(scale, dx, dy), content, viewport, limits)
                assertEquals(expected, camera.scale, 1e-4f)
                assertTrue(content.inflate(1e-3f).contains(
                    camera.toSceneX(viewport.visibleCenterX), camera.toSceneY(viewport.visibleCenterY),
                ))
            }
        }
    }

    @Test fun zoomedInExtremePansStillCoverAtLeastAQuarterOfTheVisibleArea() {
        // The clamp guarantees that the centre of the visible area is always over the map, so in the
        // worst case (map edge corner pulled to the centre) one quadrant of the visible area is covered.
        val limits = CameraBounds.zoomLimits(content, viewport, 1f)
        val failures = mutableListOf<String>()
        val centered = Camera.centeredOn(content.centerX, content.centerY, limits.max, viewport)
        for (dx in listOf(-1e6f, 0f, 1e6f)) for (dy in listOf(-1e6f, 0f, 1e6f)) {
            val camera = CameraBounds.clamp(centered.panBy(dx, dy), content, viewport, limits)
            val left = maxOf(viewport.insetLeft, camera.toScreenX(content.left))
            val right = minOf(viewport.width - viewport.insetRight, camera.toScreenX(content.right))
            val top = maxOf(viewport.insetTop, camera.toScreenY(content.top))
            val bottom = minOf(viewport.height - viewport.insetBottom, camera.toScreenY(content.bottom))
            val coverage = (right - left).coerceAtLeast(0f) * (bottom - top).coerceAtLeast(0f) /
                (viewport.visibleWidth * viewport.visibleHeight)
            if (coverage < 0.25f - 1e-4f) failures += "pan=($dx,$dy), coverage=$coverage"
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
