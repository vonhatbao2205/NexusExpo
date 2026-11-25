package com.nexus.expo.mapengine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class ProjectionTest {
    @Test fun floorCoordinatesRoundTripAcrossBlends() {
        val result = FloatArray(2)
        for (blend in listOf(0f, 0.5f, 1f)) {
            val projection = Projection.blend(blend, 85f, -14f)
            for ((x, y) in listOf(-92f to 71f, 85f to -14f, 207f to -116f)) {
                projection.unprojectFloor(projection.sceneX(x, y), projection.sceneY(x, y, 0f), result)
                assertEquals(x, result[0], 1e-3f)
                assertEquals(y, result[1], 1e-3f)
            }
        }
    }

    @Test fun zeroBlendLeavesXYUnchangedAtAnyHeight() {
        val flat = Projection.blend(0f, 18f, 73f)
        assertEquals(-7f, flat.sceneX(-7f, 42f), 1e-4f)
        assertEquals(42f, flat.sceneY(-7f, 42f, 15f), 1e-4f)
    }

    @Test fun depthIncreasesAlongRotatedYAxis() {
        // At this rotation moving towards the viewer decreases world y.
        val rotation = 135f
        val radians = Math.toRadians(rotation.toDouble())
        val projection = Projection(52f, rotation, 83f, 47f)
        val depths = listOf(-20f, 0f, 8f, 40f).map { distance ->
            projection.depth(83f + distance * sin(radians).toFloat(), 47f + distance * cos(radians).toFloat())
        }
        assertTrue(depths.zipWithNext().all { (back, front) -> front > back })
    }

    @Test fun lodSwitchesAtDpPerMetreThresholds() {
        for (density in listOf(1f, 2f)) {
            for ((dpPerMetre, expected) in listOf(
                1.699f to Lod.OVERVIEW, 1.7f to Lod.DISTRICT,
                4.199f to Lod.DISTRICT, 4.2f to Lod.DETAIL,
            )) {
                assertEquals(expected, Lod.of(dpPerMetre * density, density))
            }
        }
    }
}
