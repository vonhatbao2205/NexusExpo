package com.nexus.expo.mapengine

import com.nexus.expo.model.venue.Shape
import com.nexus.expo.model.venue.Venue
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildingFacesTest {
    private val venue by lazy {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { it.resolve("settings.gradle.kts").isFile }
        Json { ignoreUnknownKeys = true }.decodeFromString<Venue>(root.resolve("app/src/main/assets/venue/nexus_expo_2026.json").readText())
    }

    @Test fun flatPlanUsesTheEntireFootprintForEveryTopAndTap() {
        for (level in venue.levels) {
            val model = SceneModel(venue, level.id)
            val p = Projection.blend(0f, model.pivotX, model.pivotY)
            val scene = ProjectedScene(model, p)
            for (i in model.objects.indices) {
                val item = requireNotNull(scene.objectItems[i])
                val top = item.faces.single()
                assertEquals(FaceRole.TOP, top.role)
                assertArrayEquals(model.footprints[i], top.points, 0.0001f)
                assertTrue(item.hitPolygons.single() === top.points)
            }
        }
    }

    @Test fun tiltedRoofsHaveDistinctProfilesAtFullAndReducedHeight() {
        val model = SceneModel(venue, 1)
        val p = Projection.blend(1f, model.pivotX, model.pivotY)
        for (scale in listOf(1f, 0.22f)) {
            val scene = ProjectedScene(model, p, heightScaleOf = { scale })
            for ((i, obj) in model.objects.withIndex()) {
                val faces = requireNotNull(scene.objectItems[i]).faces
                fun count(role: FaceRole) = faces.count { it.role == role }
                when (obj.shape) {
                    Shape.DOME -> {
                        assertEquals(obj.id, 1, count(FaceRole.SHELL))
                        assertTrue(obj.id, faces.any { it.role == FaceRole.RIB && it.points.size == 8 * 4 })
                        assertTrue(obj.id, count(FaceRole.RIB) in 4..8)
                    }
                    Shape.ARENA -> {
                        assertEquals(obj.id, 3, count(FaceRole.SEAT))
                        assertEquals(obj.id, 12, count(FaceRole.AISLE))
                        assertEquals(obj.id, 2, count(FaceRole.CAP))
                        val center = faces.single { it.role == FaceRole.TOP }.points
                        val back = faces.last { it.role == FaceRole.CAP }.points
                        val hole = back.copyOfRange(back.size / 2, back.size)
                        assertTrue(obj.id, ProjectedScene.boundsOf(hole).width > ProjectedScene.boundsOf(center).width)
                    }
                    Shape.PODIUM -> assertEquals(obj.id, 2, count(FaceRole.CAP))
                    Shape.GALLERY -> {
                        assertEquals(obj.id, 2, count(FaceRole.CAP))
                        assertTrue(obj.id, count(FaceRole.GLASS) in 3..6)
                    }
                    Shape.CYLINDER -> {
                        // The two ribbon windows wrap the same visible perimeter.
                        assertTrue(obj.id, count(FaceRole.GLASS) >= 8)
                        assertEquals(obj.id, 0, count(FaceRole.GLASS) % 2)
                    }
                    Shape.BOX -> assertTrue(obj.id, faces.all { it.role in setOf(FaceRole.TOP, FaceRole.SHADOW, FaceRole.SIDE) })
                }
            }
        }
    }

    @Test fun boundsDepthAndRoofAnchorsFollowProjectionAndLift() {
        val model = SceneModel(venue, 1)
        for (angle in listOf(-14f, 82f, 170f)) {
            val p = Projection(52f, angle, model.pivotX, model.pivotY)
            val scene = ProjectedScene(model, p, liftOf = { 2.8f }, heightScaleOf = { 0.6f })
            for ((i, obj) in model.objects.withIndex()) {
                val item = requireNotNull(scene.objectItems[i])
                val top = item.faces.single { it.role == FaceRole.TOP }
                val x = obj.footprint.map { it.x }.average().toFloat()
                val y = obj.footprint.map { it.y }.average().toFloat()
                val z = obj.height * 0.6f + 2.8f
                assertEquals(obj.id, p.depth(x, y), item.depth, 0.001f)
                assertEquals(obj.id, p.sceneX(x, y), item.anchorX, 0.001f)
                assertEquals(obj.id, p.sceneY(x, y, z), item.anchorY, 0.001f)
                assertTrue(obj.id, item.anchorY <= item.floorY)
                assertTrue(obj.id, item.anchorY <= ProjectedScene.boundsOf(top.points).bottom)
                assertTrue(obj.id, item.hitPolygons.contains(top.points))
                for (face in item.faces) {
                    assertTrue(obj.id, face.shade.isFinite())
                    assertEquals(obj.id, face.role != FaceRole.SHADOW, item.hitPolygons.contains(face.points))
                    for (k in face.points.indices step 2) {
                        val sx = face.points[k]
                        val sy = face.points[k + 1]
                        assertTrue(obj.id, sx.isFinite() && sy.isFinite() && item.bounds.contains(sx, sy))
                    }
                }
            }
        }
    }

    @Test fun seatingAndSkylightsLeaveTheSelectedTopOutlineExposed() {
        val model = SceneModel(venue, 1)
        for (angle in listOf(Projection.ISO_ROTATION_DEG, 82f, 170f)) {
            val scene = ProjectedScene(model, Projection(52f, angle, model.pivotX, model.pivotY), liftOf = { 2.8f })
            for ((i, obj) in model.objects.withIndex()) {
                if (obj.shape != Shape.ARENA && obj.shape != Shape.GALLERY) continue
                val faces = requireNotNull(scene.objectItems[i]).faces
                val top = faces.indexOfFirst { it.role == FaceRole.TOP }
                val points = faces[top].points
                val foreground = faces.drop(top + 1)
                for (k in points.indices step 2) {
                    val j = (k + 2) % points.size
                    for (t in listOf(0f, 0.5f)) {
                        val x = points[k] + t * (points[j] - points[k])
                        val y = points[k + 1] + t * (points[j + 1] - points[k + 1])
                        assertTrue("${obj.id} at $angle", foreground.none {
                            HitTester.contains(it.points, x, y) && HitTester.distanceToEdges(it.points, x, y) > 0.001f
                        })
                    }
                }
            }
        }
    }

    @Test fun architecturalDetailsStayInsideTheWorldFootprintIncludingTheAmphitheatreCourtyard() {
        val model = SceneModel(venue, 1)
        // Keep the tilted mesh but remove height displacement to check its true plan coordinates.
        val p = Projection(52f, -14f, model.pivotX, model.pivotY, heightScale = 0f)
        val scene = ProjectedScene(model, p)
        val xy = FloatArray(2)
        for ((i, obj) in model.objects.withIndex()) {
            if (obj.shape == Shape.BOX) continue
            val footprint = model.footprints[i]
            for (face in requireNotNull(scene.objectItems[i]).hitPolygons) {
                for (k in face.indices step 2) {
                    val j = (k + 2) % face.size
                    for (t in listOf(0f, 0.5f)) {
                        p.unprojectFloor(face[k] + (face[j] - face[k]) * t, face[k + 1] + (face[j + 1] - face[k + 1]) * t, xy)
                        assertTrue(obj.id, HitTester.contains(footprint, xy[0], xy[1]) ||
                            HitTester.distanceToEdges(footprint, xy[0], xy[1]) < 0.001f)
                    }
                }
            }
        }
    }
}
