package com.nexus.expo.data

import com.nexus.expo.model.venue.Venue
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.measureNanoTime

class AssetVenueRepositoryTest {
    private val asset = File("../../app/src/main/assets/venue/nexus_expo_2026.json")

    @Test fun concurrentCallersShareOneOffThreadLoadAndAllLookupMaps() = runBlocking {
        val opens = AtomicInteger()
        val caller = Thread.currentThread()
        val repository = AssetVenueRepository {
            assertNotSame(caller, Thread.currentThread())
            opens.incrementAndGet()
            asset.inputStream()
        }
        val results = List(32) { async { repository.venue() } }.awaitAll()
        assertEquals(1, opens.get())
        val venue = results.first()
        results.forEach { assertSame(venue, it) }
        assertSame(venue.objects.first(), venue.objectById[venue.objects.first().id])
        assertEquals(venue.sessions.size, venue.sessionsByObject.values.sumOf { it.size })
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @Test fun measurePackagedCatalogue() = runBlocking {
        // Compare first usable catalogue (including the same lookup maps) in a warmed JVM.
        val json = Json { ignoreUnknownKeys = true }
        val before = mutableListOf<Long>()
        val after = mutableListOf<Long>()
        val cached = mutableListOf<Long>()
        val textDecode = mutableListOf<Long>()
        val streamDecode = mutableListOf<Long>()
        val bytes = asset.readBytes()
        repeat(11) { i ->
            val repo = AssetVenueRepository { asset.inputStream() }
            suspend fun original() = measureNanoTime {
                withContext(Dispatchers.Default) {
                    json.decodeFromString<Venue>(asset.bufferedReader().use { it.readText() })
                }.apply { zoneById; objectById; exhibitorById; sessionById; speakerById; sessionsByObject }
            }
            suspend fun current() = measureNanoTime { repo.venue() }
            if (i % 2 == 0) { before += original(); after += current() }
            else { after += current(); before += original() }
            fun text() = measureNanoTime {
                json.decodeFromString<Venue>(bytes.inputStream().bufferedReader().use { it.readText() })
            }
            fun stream() = measureNanoTime { json.decodeFromStream<Venue>(bytes.inputStream()) }
            if (i % 2 == 0) { textDecode += text(); streamDecode += stream() }
            else { streamDecode += stream(); textDecode += text() }
            cached += measureNanoTime { repeat(1000) { repo.venue() } } / 1000
        }
        fun median(values: List<Long>) = values.drop(3).sorted().let { (it[3] + it[4]) / 2 }
        println("Decode from resident bytes: before=${median(textDecode)/1e6} ms, after=${median(streamDecode)/1e6} ms")
        println("Venue ${asset.length()} bytes, warmed median: before=${median(before)/1e6} ms, " +
            "after=${median(after)/1e6} ms, cache hit=${median(cached)} ns")
    }
}
