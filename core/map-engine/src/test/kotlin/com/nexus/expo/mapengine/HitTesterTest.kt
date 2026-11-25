package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Level
import com.nexus.expo.model.venue.NavGraphData
import com.nexus.expo.model.venue.ObjectKind
import com.nexus.expo.model.venue.Pt
import com.nexus.expo.model.venue.Venue
import com.nexus.expo.model.venue.VenueObject
import com.nexus.expo.model.venue.WorldRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HitTesterTest {
    private val flat = Projection.blend(0f, 0f, 0f)
    private val identity = Camera(1f, 0f, 0f)
    private val rear = booth("rear", 0f, 0f)
    private val front = booth("front", 12f, 12f)

    private fun booth(id: String, y: Float, height: Float) = VenueObject(
        id = id, code = id, kind = ObjectKind.BOOTH, levelId = 1, zoneId = "fixture", name = id,
        footprint = listOf(Pt(0f, y), Pt(10f, y), Pt(10f, y + 10f), Pt(0f, y + 10f)),
        height = height, entrance = Pt(5f, y), navNodeId = 0,
    )

    private fun tester(projection: Projection, vararg objects: VenueObject): HitTester {
        val venue = Venue(
            id = "fixture", name = "Fixture", edition = "", tagline = "", city = "", address = "", timezone = "UTC",
            days = emptyList(), levels = listOf(Level(1, "Floor", "L1", 0f, WorldRect(0f, 0f, 10f, 22f))),
            zones = emptyList(), objects = objects.toList(), exhibitors = emptyList(), sessions = emptyList(),
            speakers = emptyList(), decor = emptyList(), nav = NavGraphData(emptyList(), emptyList()),
        )
        return HitTester(ProjectedScene(SceneModel(venue, 1), projection))
    }

    @Test fun directHitAndDistantMiss() {
        val tester = tester(flat, rear)
        assertEquals(0, tester.hitTest(5f, 5f, identity, 0f))
        assertNull(tester.hitTest(30f, 30f, identity, 2f))
    }

    @Test fun edgeSlopIsMeasuredInScreenPixels() {
        val tester = tester(flat, rear)
        val camera = Camera(3f, 70f, -20f)
        // Right edge is x=100 on screen.
        assertEquals(0, tester.hitTest(103.9f, -5f, camera, 4f))
        assertNull(tester.hitTest(104.1f, -5f, camera, 4f))
        assertNull(tester.hitTest(103.9f, -5f, camera, 4f) { false })
    }

    @Test fun tapsTrackPanAndZoomAroundOffCenterFocus() {
        val tester = tester(flat, rear)
        val panned = identity.panBy(40f, -20f)
        assertEquals(0, tester.hitTest(45f, -15f, panned, 0f))
        val zoomed = panned.zoomAround(20f, -5f, 2f, ZoomLimits(1f, 4f))
        assertEquals(0, tester.hitTest(70f, -25f, zoomed, 0f))
        assertNull(tester.hitTest(45f, -15f, zoomed, 0f))
    }

    @Test fun nearerSilhouetteWinsInEitherInputOrderAndFilterCanRevealRearBooth() {
        val tilted = Projection(45f, 0f, 0f, 0f)
        // The tall front booth projects over the rear booth at scene (5, 3).
        for (objects in listOf(listOf(rear, front), listOf(front, rear))) {
            val tester = tester(tilted, *objects.toTypedArray())
            val frontIndex = objects.indexOf(front)
            assertEquals(frontIndex, tester.hitTest(5f, 3f, identity, 0f))
            assertEquals(objects.indexOf(rear), tester.hitTest(5f, 3f, identity, 0f) { it != frontIndex })
            assertNull(tester.hitTest(5f, 3f, identity, 0f) { false })
        }
    }
}
