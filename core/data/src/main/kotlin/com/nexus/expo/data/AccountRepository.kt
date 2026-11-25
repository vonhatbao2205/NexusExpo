package com.nexus.expo.data

import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.user.*
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.*
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.*
import javax.inject.Inject
import javax.inject.Singleton

internal const val CALLBACK = "nexusexpo://auth/callback"

internal fun AuthState.owner() = when (this) {
    is AuthState.SignedIn -> profile.id
    AuthState.Guest -> GUEST
    else -> null
}

@Singleton
internal class AccountRepository @Inject constructor(
    private val client: SupabaseClient, private val prefs: DataStore<Preferences>, private val db: NexusDatabase,
    private val remote: RemoteStore, private val work: SyncQueue, private val reminders: SessionReminderScheduler,
    settings: VisitorSettings, @ApplicationScope scope: CoroutineScope,
) : AuthRepository {
    private val state = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState = state.asStateFlow()
    private val transition = Mutex()
    private val profileLock = Mutex()
    private val dao = db.visitor()

    init {
        scope.launch {
            val preferences = settings.persisted.map { it.remindersEnabled to it.reminderLeadMin }.distinctUntilChanged()
            combine(state.map { it.owner() }.distinctUntilChanged(), preferences) { owner, _ -> owner }.collectLatest { owner ->
                if (owner != null) {
                    val seats = db.withTransaction { if (dao.owner() == owner) dao.seats().first() else emptyList() }
                    reminders.reconcile(owner, seats, seats)
                }
            }
        }
        scope.launch {
            combine(client.auth.sessionStatus, prefs.data.map { it[guestKey] == true }.distinctUntilChanged()) { _, _ -> Unit }
                .collect { refreshIdentity() }
        }
        scope.launch {
            state.map { (it as? AuthState.SignedIn)?.profile?.id }.distinctUntilChanged().collectLatest { id ->
                if (id != null) {
                    var wait = 1000L
                    while (attempt { fetchProfile(id) }.isFailure) {
                        delay(wait)
                        wait = (wait * 2).coerceAtMost(60_000)
                    }
                }
            }
        }
    }

    private suspend fun refreshIdentity() = transition.withLock {
        val status = client.auth.sessionStatus.value
        if (status == SessionStatus.Initializing) return@withLock
        val user = when (status) {
            is SessionStatus.Authenticated -> status.session.user
            is SessionStatus.RefreshFailure -> client.auth.sessionManager.loadSession().user
            else -> null
        }
        val guest = prefs.data.first()[guestKey] == true
        val next = when {
            user != null -> (state.value as? AuthState.SignedIn)?.takeIf { it.profile.id == user.id }
                ?: AuthState.SignedIn(UserProfile(user.id, user.email.orEmpty(),
                    user.userMetadata?.get("display_name")?.jsonPrimitive?.contentOrNull ?: user.email.orEmpty().substringBefore('@')))
            guest -> AuthState.Guest
            else -> AuthState.SignedOut
        }
        activate(next)
        if (user != null && guest) prefs.edit { it.remove(guestKey) }
    }

    private suspend fun activate(next: AuthState) {
        val owner = next.owner()
        val previous = dao.owner()
        if (previous != owner) {
            reminders.cancelAll()
            db.switchVisitor(owner)
        }
        val newSession = state.value == AuthState.Loading || state.value.owner() != owner
        state.update { current ->
            if (current is AuthState.SignedIn && next is AuthState.SignedIn && current.profile.id == owner) current else next
        }
        if (newSession && next is AuthState.SignedIn) work.schedule(next.profile.id)
    }

    private suspend fun fetchProfile(id: String) = profileLock.withLock {
        val current = (state.value as? AuthState.SignedIn)?.profile ?: return@withLock
        if (current.id == id) publish(remote.profile(id, current.email))
    }

    private fun publish(profile: UserProfile) {
        state.update { if (it.owner() == profile.id) AuthState.SignedIn(profile) else it }
    }

    override suspend fun signUp(email: String, password: String, displayName: String): AuthResult = attempt {
        client.auth.awaitInitialization()
        client.auth.signUpWith(Email, redirectUrl = CALLBACK) {
            this.email = email
            this.password = password
            data = buildJsonObject { put("display_name", displayName) }
        }
        if (client.auth.currentSessionOrNull() == null) AuthResult.NeedsEmailConfirmation(email)
        else { refreshIdentity(); AuthResult.Success }
    }.getOrElse { it.authFailure() }

    override suspend fun signIn(email: String, password: String): AuthResult = authAction {
        client.auth.awaitInitialization()
        client.auth.signInWith(Email) { this.email = email; this.password = password }
        refreshIdentity()
    }

    override suspend fun resendConfirmation(email: String) = authAction {
        client.auth.resendEmail(OtpType.Email.SIGNUP, email, redirectUrl = CALLBACK)
    }

    override suspend fun sendPasswordReset(email: String) = authAction {
        client.auth.resetPasswordForEmail(email, redirectUrl = CALLBACK)
    }

    override suspend fun continueAsGuest() {
        client.auth.awaitInitialization()
        if (client.auth.currentSessionOrNull() != null || state.value is AuthState.SignedIn) signOut()
        prefs.edit { it[guestKey] = true }
        refreshIdentity()
    }

    override suspend fun signOut() {
        client.auth.awaitInitialization()
        attempt { client.auth.signOut(SignOutScope.LOCAL) }
        clearLocalSession()
    }

    private suspend fun clearLocalSession() {
        transition.withLock {
            prefs.edit { it.remove(guestKey) }
            client.auth.clearSession()
            activate(AuthState.SignedOut)
        }
    }

    override suspend fun deleteAccount() = authAction {
        client.postgrest.rpc("delete_my_account")
        clearLocalSession()
    }

    override suspend fun updateProfile(displayName: String, company: String, jobTitle: String, interests: List<String>) = attempt {
        profileLock.withLock {
            val current = (state.value as AuthState.SignedIn).profile
            remote.profile(current.id, current.email, buildJsonObject {
                put("display_name", displayName)
                put("company", company)
                put("job_title", jobTitle)
                put("interests", JsonArray(interests.map(::JsonPrimitive)))
            }).also(::publish)
        }
    }

    override fun handleDeepLink(uri: String): Boolean {
        val link = Uri.parse(uri)
        if (link.scheme != "nexusexpo" || link.encodedAuthority != "auth" || link.path != "/callback") return false
        if (link.getQueryParameter("code") == null && link.getQueryParameter("error") == null) return false
        client.handleDeeplinks(Intent(Intent.ACTION_VIEW, link))
        return true
    }

    private suspend inline fun authAction(block: () -> Unit): AuthResult =
        attempt { block(); AuthResult.Success }.getOrElse { it.authFailure() }
}
