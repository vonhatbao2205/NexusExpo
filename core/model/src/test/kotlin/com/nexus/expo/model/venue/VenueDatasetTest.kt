package com.nexus.expo.model.venue

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.geom.Area
import java.awt.geom.Path2D
import java.awt.geom.Point2D
import java.io.File

class VenueDatasetTest {
    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val venue by lazy {
            val root = generateSequence(File(System.getProperty("user.dir"))) { it.parentFile }
                .first { it.resolve("settings.gradle.kts").isFile }
            json.decodeFromString<Venue>(
                root.resolve("app/src/main/assets/venue/nexus_expo_2026.json").readText(),
            )
        }
    }

    @Test fun eachLevelHasTheExpectedNumberOfInteractiveObjects() {
        val levels = venue.levels.map { it.id }.toSet()
        assertEquals(setOf(1, 2), levels)
        assertTrue(venue.objects.all { it.levelId in levels })
        for (level in levels) {
            val count = venue.objectsOnLevel(level).size
            assertTrue("Level $level has $count objects", count in 50..250)
        }
        assertTrue("Only ${venue.objects.size} objects", venue.objects.size > 250)
    }

    @Test fun identifiersAreUnique() {
        val ids = listOf(venue.id) + venue.zones.map { it.id } + venue.objects.map { it.id } +
            venue.exhibitors.map { it.id } + venue.sessions.map { it.id } + venue.speakers.map { it.id }
        fun <T> checkIds(group: String, values: List<T>) {
            val duplicates = values.groupingBy { it }.eachCount().filterValues { it > 1 }
            assertTrue("Duplicate $group IDs: $duplicates", duplicates.isEmpty())
        }
        checkIds("venue entity", ids)
        checkIds("level", venue.levels.map { it.id })
        checkIds("day", venue.days.map { it.index })
        checkIds("navigation node", venue.nav.nodes.map { it.id })
    }

    @Test fun exhibitorsAndBoothsPointToEachOther() {
        for (exhibitor in venue.exhibitors) {
            assertEquals("Exhibitor ${exhibitor.id}, booth ${exhibitor.boothId}", exhibitor.id,
                venue.objectById[exhibitor.boothId]?.exhibitorId)
        }
        for (obj in venue.objects) {
            val exhibitor = obj.exhibitorId ?: continue
            assertEquals("Object ${obj.id}, exhibitor $exhibitor", obj.id, venue.exhibitorById[exhibitor]?.boothId)
        }
    }

    @Test fun everyReferencedZoneExists() {
        val references = venue.objects.map { it.id to it.zoneId } +
            venue.exhibitors.map { it.id to it.zoneId } + venue.sessions.map { it.id to it.zoneId } +
            venue.decor.mapNotNull { decor -> decor.zoneId?.let { decor.kind.name to it } }
        for ((owner, zoneId) in references) {
            assertNotNull("$owner references missing zone $zoneId", venue.zoneById[zoneId])
        }
    }

    private data class Slot(val room: String, val day: Int, val start: Int, val end: Int, val id: String)

    private fun checkSchedule(slots: List<Slot>) {
        for ((_, group) in slots.groupBy { it.room to it.day }) {
            for (slot in group) assertTrue("Invalid interval $slot", slot.end > slot.start)
            for ((previous, next) in group.sortedBy { it.start }.zipWithNext()) {
                assertTrue("Overlap: $previous and $next", previous.end <= next.start)
            }
        }
    }

    @Test fun sessionsUseBookableVenuesAndDoNotOverlapInTheSameRoom() {
        val allowed = setOf(ObjectKind.HALL, ObjectKind.STAGE, ObjectKind.MEETING_ROOM)
        for (s in venue.sessions) {
            assertTrue("Invalid venue ${s.objectId} for ${s.id}", venue.objectById[s.objectId]?.kind in allowed)
        }
        checkSchedule(venue.sessions.map { Slot(it.objectId, it.day, it.startMin, it.endMin, it.id) })
    }

    @Test fun baselineSlotsBelongToMeetingRoomsAndDoNotOverlap() {
        for (slot in venue.roomBaselineBusy) {
            assertEquals(slot.toString(), ObjectKind.MEETING_ROOM, venue.objectById[slot.roomId]?.kind)
        }
        checkSchedule(venue.roomBaselineBusy.map { Slot(it.roomId, it.day, it.startMin, it.endMin, "baseline") })
    }

    @Test fun allObjectNavigationNodesExistAndShareOneConnectedComponent() {
        val neighbors = venue.nav.nodes.associate { it.id to mutableListOf<Int>() }
        for ((a, b) in venue.nav.edges) {
            assertTrue("Edge ($a,$b) has an unknown endpoint", a in neighbors && b in neighbors)
            neighbors.getValue(a).add(b)
            neighbors.getValue(b).add(a)
        }
        for (obj in venue.objects) assertTrue("${obj.id}: missing node ${obj.navNodeId}", obj.navNodeId in neighbors)
        // In an undirected graph, reaching every entrance from one entrance proves pairwise reachability.
        val start = venue.objects.first().navNodeId
        val queue = ArrayDeque(listOf(start))
        val seen = mutableSetOf(start)
        while (queue.isNotEmpty()) {
            for (node in neighbors.getValue(queue.removeFirst())) if (seen.add(node)) queue.addLast(node)
        }
        val unreachable = venue.objects.filter { it.navNodeId !in seen }.map { it.id }
        assertTrue("Unreachable objects: $unreachable", unreachable.isEmpty())
    }

    @Test fun footprintsHavePositiveSignedArea() {
        for (obj in venue.objects) {
            val points = obj.footprint
            assertTrue("${obj.id} has fewer than three vertices", points.size >= 3)
            val twiceArea = points.indices.sumOf { i ->
                val a = points[i]
                val b = points[(i + 1) % points.size]
                a.x.toDouble() * b.y - b.x.toDouble() * a.y
            }
            assertTrue("${obj.id}: signed area = ${twiceArea / 2}", twiceArea > 0)
        }
    }

    @Test fun footprintsOnTheSameLevelHaveDisjointInteriors() {
        val overlaps = mutableListOf<String>()
        for (level in venue.levels) {
            val objects = venue.objectsOnLevel(level.id)
            val polygons = objects.map { obj ->
                Area(Path2D.Double().apply {
                    val points = obj.footprint
                    moveTo(points.first().x.toDouble(), points.first().y.toDouble())
                    for (p in points.drop(1)) lineTo(p.x.toDouble(), p.y.toDouble())
                    closePath()
                })
            }
            val samples = polygons.map(::interiorSamples)
            for (i in objects.indices) for (j in i + 1 until objects.size) {
                if (!objects[i].bounds.intersects(objects[j].bounds)) continue
                val witness = samples[i].firstOrNull(polygons[j]::contains)
                    ?: samples[j].firstOrNull(polygons[i]::contains)
                // Exact intersection catches thin crossings between samples and permits boundary-only contact.
                if (witness != null || !Area(polygons[i]).apply { intersect(polygons[j]) }.isEmpty) {
                    overlaps += "${objects[i].id} / ${objects[j].id} on level ${level.id}" +
                        (witness?.let { " at (${it.x}, ${it.y})" } ?: "")
                }
            }
        }
        assertTrue(overlaps.joinToString("\n"), overlaps.isEmpty())
    }

    private fun interiorSamples(polygon: Area): List<Point2D.Double> {
        val bounds = polygon.bounds2D
        val radius = minOf(bounds.width, bounds.height) * 1e-6
        return buildList {
            for (col in 1..5) for (row in 1..5) {
                val x = bounds.minX + col * bounds.width / 6
                val y = bounds.minY + row * bounds.height / 6
                if (polygon.contains(x - radius, y - radius, 2 * radius, 2 * radius)) add(Point2D.Double(x, y))
            }
        }
    }
}
