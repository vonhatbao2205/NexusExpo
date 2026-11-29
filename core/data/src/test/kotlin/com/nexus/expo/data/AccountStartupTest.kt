package com.nexus.expo.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.nexus.expo.model.user.AuthState
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.auth.user.UserSession
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountStartupTest {
    private val builds = AtomicInteger()
    private val clients = SupabaseClientHolder {
        builds.incrementAndGet()
        error("Unexpected client construction during local startup")
    }

    private fun VisitorFixture.account(
        store: DataStore<Preferences> = prefs,
        database: NexusDatabase = db,
        sessions: SessionManager = MemorySessionManager(),
    ): AccountRepository {
        val visitorSettings = VisitorSettings(store, scope)
        return AccountRepository(clients, { sessions }, store, database, RemoteStore(clients), SyncQueue(context),
            SessionReminderScheduler(context, venue, visitorSettings, database), visitorSettings, scope)
    }

    @Test fun returningGuestRestoresLocalEditsWithoutConstructingSupabase() = runBlocking {
        VisitorFixture().use { f ->
            f.prefs.edit { it[guestKey] = true }
            f.db.switchVisitor(GUEST)
            f.dao.save(Favorite("saved"))
            val account = f.account()
            withTimeout(5000) { account.authState.first { it == AuthState.Guest } }
            assertTrue(f.dao.favorite("saved"))
            assertEquals(0, builds.get())
        }
    }

    @Test fun firstVisitAndContinueAsGuestStayLocal() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            try {
                val account = f.account()
                withTimeout(5000) { account.authState.first { it == AuthState.SignedOut } }
                account.continueAsGuest()
                assertEquals(AuthState.Guest, account.authState.value)
                assertEquals(GUEST, f.dao.owner())
                assertEquals(0, builds.get())
            } finally { WorkManagerTestInitHelper.closeWorkDatabase() }
        }
    }

    @Test fun offlineSignedInVisitorRestoresExistingSessionWithoutAClient() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            try {
                val owner = "saved-owner"
                f.db.switchVisitor(owner)
                f.dao.save(Favorite("saved"))
                val session = UserSession(accessToken = "fixture", refreshToken = "", expiresIn = 3600,
                    tokenType = "bearer", user = UserInfo(aud = "authenticated", id = owner))
                val account = f.account(sessions = MemorySessionManager(session))
                val signedIn = withTimeout(5000) { account.authState.first { it is AuthState.SignedIn } } as AuthState.SignedIn
                assertEquals(owner, signedIn.profile.id)
                assertTrue(f.dao.favorite("saved"))
                assertEquals(0, builds.get())
            } finally { WorkManagerTestInitHelper.closeWorkDatabase() }
        }
    }

    @Test fun pendingResetFollowsTheVisitorItWasOpenedFor() = runBlocking {
        VisitorFixture().use { f ->
            WorkManagerTestInitHelper.initializeTestWorkManager(f.context, Configuration.Builder().build())
            try {
                val owner = "reset-owner"
                val session = UserSession(accessToken = "fixture", refreshToken = "", expiresIn = 3600,
                    tokenType = "bearer", user = UserInfo(aud = "authenticated", id = owner))
                f.prefs.edit { it[recoveryKey] = owner }
                val account = f.account(sessions = MemorySessionManager(session))
                withTimeout(5000) { account.passwordRecovery.first { it } }
                f.prefs.edit { it[recoveryKey] = "someone-else" }
                withTimeout(5000) { account.passwordRecovery.first { !it } }
                assertEquals(0, builds.get())
            } finally { WorkManagerTestInitHelper.closeWorkDatabase() }
        }
    }

    @Test fun expiredLinkIsReportedWithoutTouchingTheSession() = runBlocking {
        VisitorFixture().use { f ->
            val account = f.account()
            withTimeout(5000) { account.authState.first { it == AuthState.SignedOut } }
            assertFalse(account.handleDeepLink("nexusexpo://auth/elsewhere?code=1"))
            assertFalse(account.handleDeepLink("nexusexpo://auth/callback"))
            assertTrue(account.handleDeepLink("nexusexpo://auth/callback?error=access_denied&error_code=otp_expired"))
            assertTrue(account.authLinkFailed.value)
            account.dismissAuthLinkFailure()
            assertFalse(account.authLinkFailed.value)
            assertEquals(AuthState.SignedOut, account.authState.value)
            assertEquals(0, builds.get())
        }
    }

    @Test fun retryReadsPreferencesAgainBeforeExposingGuestData() = runBlocking {
        VisitorFixture().use { f ->
            f.prefs.edit { it[guestKey] = true }
            f.db.switchVisitor(GUEST)
            f.dao.save(Favorite("saved"))
            val unreadable = AtomicBoolean(true)
            val store = object : DataStore<Preferences> by f.prefs {
                override val data = flow {
                    if (unreadable.get()) throw IOException("Preferences unavailable")
                    emitAll(f.prefs.data)
                }
            }
            val account = f.account(store)
            withTimeout(5000) { account.startupFailed.first { it } }
            assertEquals(AuthState.Loading, account.authState.value)
            assertTrue(f.dao.favorite("saved"))
            unreadable.set(false)
            account.retryStartup()
            withTimeout(5000) { account.authState.first { it == AuthState.Guest } }
            assertFalse(account.startupFailed.value)
            assertTrue(f.dao.favorite("saved"))
            assertEquals(0, builds.get())
        }
    }

    @Test fun retryReopensRoomBeforeChoosingADestination() = runBlocking {
        VisitorFixture().use { f ->
            val unreadable = AtomicBoolean(true)
            val db = Room.inMemoryDatabaseBuilder(f.context, NexusDatabase::class.java)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        if (unreadable.get()) throw IllegalStateException("Database unavailable")
                    }
                }).build()
            try {
                val account = f.account(database = db)
                withTimeout(5000) { account.startupFailed.first { it } }
                assertEquals(AuthState.Loading, account.authState.value)
                unreadable.set(false)
                account.retryStartup()
                withTimeout(5000) { account.authState.first { it == AuthState.SignedOut } }
                assertFalse(account.startupFailed.value)
                assertEquals(0, builds.get())
            } finally { db.close() }
        }
    }
}
