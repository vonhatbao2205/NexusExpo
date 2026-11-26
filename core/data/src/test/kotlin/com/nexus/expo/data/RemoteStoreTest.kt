package com.nexus.expo.data

import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.nexus.expo.model.user.*
import com.russhwolf.settings.SettingsInitializer
import com.sun.net.httpserver.HttpServer
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.createDefaultSessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.minimalConfig
import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.IOException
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
    private data class Request(val method: String, val path: String, val query: String?, val prefer: String?, val body: String)
    private val received = LinkedBlockingQueue<Request>()
    private lateinit var http: HttpServer
    private lateinit var client: SupabaseClient
    private lateinit var clients: SupabaseClientHolder
    private lateinit var remote: RemoteStore
    private val owner = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
    @Volatile private var response = "[]"
    @Volatile private var status = 200

    @Volatile private var handler: ((Request) -> Pair<Int, String>)? = null

    @OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)
    @Before fun connect() = runBlocking {
        http = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        http.createContext("/rest/v1/") { exchange ->
            exchange.use {
                val request = Request(it.requestMethod, it.requestURI.path, it.requestURI.query, it.requestHeaders.getFirst("Prefer"),
                    it.requestBody.bufferedReader().readText())
                received.add(request)
                val (code, body) = handler?.invoke(request) ?: (status to response)
                val bytes = body.toByteArray()
                it.responseHeaders.set("Content-Type", "application/json")
                it.sendResponseHeaders(code, bytes.size.toLong())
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
        clients = SupabaseClientHolder { client }
        clients.get()
        remote = RemoteStore(clients)
    }

    @After fun close() = runBlocking {
        try { if (::client.isInitialized) client.close() } finally { http.stop(0) }
    }

    private fun next() = requireNotNull(received.poll(2, TimeUnit.SECONDS))

    @OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)
    @Test fun localSessionReaderUsesTheSdkStorageFromExistingInstalls() = runBlocking {
        SettingsInitializer().create(ApplicationProvider.getApplicationContext())
        val manager = client.auth.createDefaultSessionManager()
        val session = requireNotNull(client.auth.currentSessionOrNull())
        manager.saveSession(session)
        try {
            val config = SupabaseConfig("http://127.0.0.1:${http.address.port}", "local-fixture")
            assertEquals(session, DataModule.sessions(config).loadSession())
        } finally { manager.deleteSession() }
    }

    @Test fun simultaneousFirstRequestsBuildOneClientOffTheCallingThread() = runBlocking {
        val caller = Thread.currentThread()
        val calls = java.util.concurrent.atomic.AtomicInteger()
        val holder = SupabaseClientHolder {
            assertNotSame(caller, Thread.currentThread())
            calls.incrementAndGet()
            client
        }
        (1..12).map { async { holder.get() } }.awaitAll().forEach { assertSame(client, it) }
        assertEquals(1, calls.get())
    }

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
    @Test fun pagingContinuesPastTheServerCapAndScopesEveryPage() = runBlocking {
        handler = { req ->
            val page = when {
                !req.path.endsWith("/favorites") -> "[]"
                "object_id=gt.B" in req.query.orEmpty() -> "[]"
                "object_id=gt.A" in req.query.orEmpty() -> """[{"object_id":"B"}]"""
                else -> """[{"object_id":"A"}]"""
            }
            200 to page
        }
        assertEquals(listOf("A", "B"), remote.snapshot(owner).favorites)
        val pages = received.filter { it.path.endsWith("/favorites") }
        assertEquals(3, pages.size)
        assertTrue(pages.all { "user_id=eq.$owner" in it.query.orEmpty() })
    }

    @Test fun expiredJwtAndChangedOwnerAskForSignIn() = runBlocking {
        status = 401
        response = """{"code":"PGRST301","message":"JWT expired"}"""
        val expired = requireNotNull(attempt { remote.register(owner, "S") }.exceptionOrNull())
        assertEquals(RegistrationFailure.NOT_SIGNED_IN, expired.registrationFailure().reason)
        assertEquals("Please sign in again.", expired.bookingFailure().message)
        val changed = requireNotNull(attempt { remote.register("other", "S") }.exceptionOrNull())
        assertEquals(RegistrationFailure.NOT_SIGNED_IN, changed.registrationFailure().reason)
    }

    @Test fun invalidRevisionDoesNotStarveOtherPushesOrOverwriteItsLocalValue() = runBlocking {
        VisitorFixture().use { f ->
            f.db.switchVisitor(owner)
            for (id in listOf("invalid", "valid")) {
                f.dao.save(Favorite(id))
                f.dao.enqueue(Collection.FAVORITE, id, false, true)
            }
            handler = { req ->
                when {
                    req.method == "POST" && "invalid" in req.body -> 400 to """{"code":"23514","message":"invalid"}"""
                    req.method == "GET" && req.path.endsWith("/favorites") && "gt." !in req.query.orEmpty() ->
                        200 to """[{"object_id":"valid"}]"""
                    else -> 200 to "[]"
                }
            }
            val sync = VisitorSync(f.db, remote, ReservationGate(), f.reminders)
            sync.run(owner)
            val rejected = f.dao.pending().single()
            assertEquals("invalid", rejected.itemId)
            assertFalse(rejected.knownAbsent)
            assertEquals(listOf("invalid", "valid"), f.dao.favorites().first())
            assertEquals(true, f.dao.hydrated())
            handler = { 503 to """{"code":"unavailable","message":"retry"}""" }
            assertTrue(attempt { sync.run(owner) }.isFailure)
            assertEquals(rejected, f.dao.pending().single())
        }
    }

    @Test fun oldHttpReplyCannotAcknowledgeAnEditMadeDuringThePush() = runBlocking {
        VisitorFixture().use { f ->
            f.db.switchVisitor(owner)
            f.dao.save(Favorite("F"))
            f.dao.enqueue(Collection.FAVORITE, "F", false, true)
            handler = { req ->
                if (req.method == "POST") runBlocking {
                    f.dao.removeFavorite("F")
                    f.dao.enqueue(Collection.FAVORITE, "F", true)
                }
                if (req.method == "GET" && req.path.endsWith("/favorites") && "gt." !in req.query.orEmpty())
                    200 to """[{"object_id":"F"}]""" else 200 to "[]"
            }
            VisitorSync(f.db, remote, ReservationGate(), f.reminders).run(owner)
            assertTrue(f.dao.pending().single().remove)
            assertFalse(f.dao.favorite("F"))
        }
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)
    @Test fun refreshWithMissingStorageCanRecoverAndRefreshedEmailKeepsProfileFields() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            val session = client.auth.currentSessionOrNull()!!
            val failure = SessionStatus.RefreshFailure(RefreshFailureCause.NetworkError(IOException()))
            client.auth.setSessionStatus(failure)
            val account = AccountRepository(clients, { client.auth.sessionManager }, f.prefs, f.db, remote, SyncQueue(f.context), f.reminders, f.settings, f.scope)
            withTimeout(5000) { account.authState.first { it == AuthState.SignedOut } }
            handler = { 200 to """[{"display_name":"Saved","company":"Nexus","job_title":"","interests":[],"badge_tier":"pro"}]""" }
            client.auth.importSession(session)
            withTimeout(5000) { account.authState.first { (it as? AuthState.SignedIn)?.profile?.company == "Nexus" } }
            val updated = session.copy(user = session.user!!.copy(email = "new@example.org"))
            client.auth.importSession(updated)
            val refreshed = withTimeout(5000) {
                account.authState.first { (it as? AuthState.SignedIn)?.profile?.email == "new@example.org" }
            } as AuthState.SignedIn
            assertEquals("pro", refreshed.profile.badgeTier)
            f.dao.save(Favorite("pending"))
            client.auth.sessionManager.saveSession(updated)
            client.auth.setSessionStatus(failure)
            assertEquals(updated.user!!.id, f.dao.owner())
            assertTrue(f.dao.favorite("pending"))
            account.signOut()
            assertEquals(AuthState.SignedOut, account.authState.value)
            assertNull(f.dao.owner())
            assertFalse(f.dao.favorite("pending"))
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @Test fun registrationUsesServerDespiteAStaleSeatAndLateDeleteCannotTouchANewVisit() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            val id = f.venue.venue().sessions.first().id
            val replacement = Seat(id, "registered", 123)
            handler = { req ->
                when {
                    req.path.endsWith("/profiles") ->
                        200 to """[{"display_name":"A","company":"","job_title":"","interests":[],"badge_tier":"visitor"}]"""
                    req.method == "POST" ->
                        200 to """[{"session_id":"$id","status":"waitlisted","created_at":"2026-12-10T02:00:00Z"}]"""
                    req.method == "DELETE" -> {
                        runBlocking {
                            f.db.switchVisitor(null)
                            f.db.switchVisitor(owner)
                            f.dao.save(replacement)
                        }
                        200 to "[]"
                    }
                    else -> 200 to "[]"
                }
            }
            val account = AccountRepository(clients, { client.auth.sessionManager }, f.prefs, f.db, remote, SyncQueue(f.context), f.reminders, f.settings, f.scope)
            withTimeout(5000) { account.authState.first { it is AuthState.SignedIn } }
            val gate = ReservationGate()
            // The foreground watcher is stopped; this test exercises the explicit reservation APIs.
            val stopped = CoroutineScope(Job().apply { cancel() } + Dispatchers.Default)
            val live = LiveVenue(clients, account, { NetworkMonitor(f.context, stopped) }, remote, f.db,
                VisitorSync(f.db, remote, gate, f.reminders), stopped)
            val registrations = SessionRegistrations(f.db, account, f.venue, remote, gate, f.reminders, live, f.scope)
            f.dao.save(Seat(id, "registered", 1))
            assertEquals(RegistrationResult.Waitlisted(id), registrations.register(id))
            assertEquals("waitlisted", f.dao.seat(id)?.status)
            assertTrue(registrations.cancel(id).exceptionOrNull() is VisitorSessionChanged)
            assertEquals(replacement, f.dao.seat(id))
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)
    @Test fun coldOfflineRefreshPreservesSavedAccountUntilExplicitGuestTransition() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            f.db.switchVisitor(owner)
            f.dao.save(Favorite("saved"))
            client.auth.sessionManager.saveSession(client.auth.currentSessionOrNull()!!)
            client.auth.setSessionStatus(SessionStatus.RefreshFailure(RefreshFailureCause.NetworkError(IOException())))
            val account = AccountRepository(clients, { client.auth.sessionManager }, f.prefs, f.db, remote, SyncQueue(f.context), f.reminders, f.settings, f.scope)
            withTimeout(5000) { account.authState.first { it is AuthState.SignedIn } }
            assertTrue(f.dao.favorite("saved"))
            assertEquals(RegistrationFailure.OFFLINE,
                requireNotNull(attempt { remote.register(owner, "S") }.exceptionOrNull()).registrationFailure().reason)
            account.continueAsGuest()
            assertEquals(AuthState.Guest, account.authState.value)
            assertEquals(GUEST, f.dao.owner())
            assertFalse(f.dao.favorite("saved"))
            WorkManagerTestInitHelper.closeWorkDatabase()
        }
    }

    @Test fun alreadyDrainedEditWorkSkipsHttpButAnExplicitOrRetriedPullStillHydrates() = runBlocking {
        VisitorFixture().use { f ->
            f.db.switchVisitor(owner)
            val sync = VisitorSync(f.db, remote, ReservationGate(), f.reminders)
            sync.run(owner, refresh = false)
            assertTrue(received.isEmpty())
            assertEquals(false, f.dao.hydrated())
            sync.run(owner, refresh = true)
            assertEquals(true, f.dao.hydrated())
            assertTrue(received.any { it.path.endsWith("/plan_items") })
        }
    }

    @Test fun serverCapacityAndRegisteredCountComeFromTheSameSessionRow() = runBlocking {
        handler = { req ->
            if ("id=gt.S" in req.query.orEmpty()) 200 to "[]"
            else 200 to """[{"id":"S","capacity":12,"registered_count":12}]"""
        }
        val live = remote.counts().getValue("S")
        assertEquals(SessionLive("S", 12, 12), live)
        assertTrue(live.isFull)
        assertTrue(next().query.orEmpty().contains("capacity"))
    }

}
