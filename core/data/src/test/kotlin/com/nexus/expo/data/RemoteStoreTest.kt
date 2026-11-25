package com.nexus.expo.data

import com.nexus.expo.model.user.BookingFailure
import com.sun.net.httpserver.HttpServer
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RemoteStoreTest {
    private data class Request(val path: String, val query: String?, val prefer: String?, val body: String)
    private val received = LinkedBlockingQueue<Request>()
    private lateinit var http: HttpServer
    private lateinit var client: SupabaseClient
    private lateinit var remote: RemoteStore
    private val owner = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    @Volatile private var response = "[]"
    @Volatile private var status = 200

    @OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)
    @Before fun connect() = runBlocking {
        http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/rest/v1/") { exchange ->
            exchange.use {
                received.add(Request(it.requestURI.path, it.requestURI.query, it.requestHeaders.getFirst("Prefer"),
                    it.requestBody.bufferedReader().readText()))
                val bytes = response.toByteArray()
                it.responseHeaders.set("Content-Type", "application/json")
                it.sendResponseHeaders(status, bytes.size.toLong())
                it.responseBody.write(bytes)
            }
        }
        http.start()
        client = createSupabaseClient("http://127.0.0.1:${http.address.port}", "local-fixture") {
            httpEngine = OkHttp.create()
            install(Auth) {
                minimalConfig()
                autoSetupPlatform = false
            }
            install(Postgrest)
        }
        client.auth.importSession(UserSession(accessToken = "fixture", refreshToken = "", expiresIn = 3600,
            tokenType = "bearer", user = UserInfo(aud = "authenticated", id = owner)))
        remote = RemoteStore(client)
    }

    @After fun close() = runBlocking {
        try { if (::client.isInitialized) client.close() } finally { http.stop(0) }
    }

    private fun next() = requireNotNull(received.poll(2, TimeUnit.SECONDS))

    @Test fun onlyServerResponseDecidesRegistrationStatus() = runBlocking {
        response = """[{"session_id":"S","status":"waitlisted","created_at":"2026-12-10T02:00:00Z"}]"""
        val seat = remote.register(owner, "S")
        val request = next()
        assertEquals("/rest/v1/registrations", request.path)
        assertTrue(request.prefer.orEmpty().contains("return=representation"))
        assertEquals(setOf("user_id", "session_id"), Json.parseToJsonElement(request.body).jsonArray.single().jsonObject.keys)
        assertEquals("waitlisted", seat.status)
        assertEquals(ExpoTime.instant(1, 540).toEpochMilli(), seat.created)
    }

    @Test fun bookingUsesExpoOffsetAndMapsRealPostgrestExclusionErrors() = runBlocking {
        response = """[{"id":"B","room_id":"R","starts_at":"2026-12-11T03:00:00Z","ends_at":"2026-12-11T03:45:00Z","title":"Morning","created_at":"2026-12-10T02:00:00Z"}]"""
        val booking = remote.book(owner, "R", 2, 600, 645, "Morning")
        assertEquals(2, booking.day)
        assertEquals(645, booking.endMin)
        val fields = Json.parseToJsonElement(next().body).jsonArray.single().jsonObject
        assertEquals("2026-12-11T03:00:00Z", fields.getValue("starts_at").jsonPrimitive.content)
        status = 409
        response = """{"code":"23P01","message":"slot already taken","hint":null,"details":null}"""
        val failure = attempt { remote.book(owner, "R", 2, 600, 645, "Morning") }.exceptionOrNull()
        assertEquals(BookingFailure.SLOT_TAKEN, requireNotNull(failure).bookingFailure().reason)
    }

    @Test fun favoriteReplayIgnoresDuplicatesAndDeleteIsOwnerScoped() = runBlocking {
        remote.push(owner, Pending(Collection.FAVORITE, "F", false, false), null)
        val upsert = next()
        assertTrue(upsert.prefer.orEmpty().contains("resolution=ignore-duplicates"))
        assertTrue(upsert.query.orEmpty().contains("on_conflict=user_id,object_id"))
        remote.push(owner, Pending(Collection.FAVORITE, "F", true, false), null)
        val delete = next()
        assertTrue(delete.query.orEmpty().contains("user_id=eq.$owner"))
        assertTrue(delete.query.orEmpty().contains("object_id=eq.F"))
    }
}
