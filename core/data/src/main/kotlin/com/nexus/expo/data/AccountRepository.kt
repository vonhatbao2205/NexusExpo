package com.nexus.expo.data

import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.room.withTransaction
import com.nexus.expo.model.repository.AuthRepository
import com.nexus.expo.model.user.*
import dagger.Lazy
import io.github.jan.supabase.auth.*
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionSource
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.channels.Channel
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

/** Local identity startup status for the app shell. */
interface StartupAuthRepository : AuthRepository {
    /** True when local storage could not establish the active visitor. */
    val startupFailed: StateFlow<Boolean>

    /** Reopens local storage and reconciles the current visitor again. */
    fun retryStartup()
}

@Singleton
internal class AccountRepository @Inject constructor(
    private val clients: SupabaseClientHolder, private val sessions: Lazy<SessionManager>,
    private val prefs: DataStore<Preferences>, private val db: NexusDatabase,
    private val remote: RemoteStore, private val work: SyncQueue, private val reminders: SessionReminderScheduler,
    private val settings: VisitorSettings, @ApplicationScope private val scope: CoroutineScope,
) : StartupAuthRepository {
    private val state = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState = state.asStateFlow()
    private val transition = Mutex()
    private val profileLock = Mutex()
    private val dao = db.visitor()

    private val failed = MutableStateFlow(false)
    override val startupFailed = failed.asStateFlow()

    override val passwordRecovery: StateFlow<Boolean> = combine(state, prefs.data.map { it[recoveryKey] }) { auth, id ->
        id != null && auth is AuthState.SignedIn && auth.profile.id == id
    }.stateIn(scope, SharingStarted.Eagerly, false)
    private val linkFailed = MutableStateFlow(false)
    override val authLinkFailed = linkFailed.asStateFlow()
    private val retry = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                attempt {
                    coroutineScope {
                        launch { observeReminders() }
                        observeIdentity()
                    }
                }.onFailure {
                    state.value = AuthState.Loading
                    failed.value = true
                    retry.receive()
                }
            }
        }
        scope.launch {
            combine(state, clients.initialized) { auth, client ->
                (auth as? AuthState.SignedIn)?.profile?.id?.takeIf { client != null }
            }.distinctUntilChanged().collectLatest { id ->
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

    override fun retryStartup() {
        if (failed.compareAndSet(true, false)) {
            settings.retryRead()
            retry.trySend(Unit)
        }
    }

    private suspend fun observeReminders() {
        val preferences = settings.settings.map { it.remindersEnabled to it.reminderLeadMin }.distinctUntilChanged()
        combine(state.map { it.owner() }.distinctUntilChanged(), preferences) { owner, _ -> owner }.collectLatest { owner ->
            if (owner != null) {
                val seats = db.withTransaction { if (dao.owner() == owner) dao.seats().first() else emptyList() }
                reminders.reconcile(owner, seats, seats)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observeIdentity() {
        val status = clients.initialized.flatMapLatest { it?.auth?.sessionStatus ?: flowOf(null) }
        combine(status, settings.preferences.map { it[guestKey] }.distinctUntilChanged()) { _, _ -> Unit }
            .collect { refreshIdentity() }
    }

    private suspend fun storedUser() = try {
        sessions.get().loadSession().user
    } catch (_: NoSessionFoundException) {
        null
    }

    private suspend fun refreshIdentity() = transition.withLock {
        val status = clients.initialized.value?.auth?.sessionStatus?.value
        if (status == SessionStatus.Initializing && state.value != AuthState.Loading) return@withLock
        val user = when (status) {
            null, SessionStatus.Initializing, is SessionStatus.RefreshFailure -> storedUser()
            is SessionStatus.Authenticated -> status.session.user
            else -> null
        }
        val guest = prefs.data.first()[guestKey] == true
        val next = when {
            user != null -> AuthState.SignedIn(UserProfile(user.id, user.email.orEmpty(),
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
            db.switchVisitor(owner)
            reminders.cancelAll()
        }
        val newSession = state.value == AuthState.Loading || state.value.owner() != owner
        if (newSession && next is AuthState.SignedIn) work.schedule(next.profile.id, refresh = true)
        state.update { current ->
            if (current is AuthState.SignedIn && next is AuthState.SignedIn && current.profile.id == owner)
                current.copy(profile = current.profile.copy(email = next.profile.email)) else next
        }
    }

    private suspend fun fetchProfile(id: String) = profileLock.withLock {
        val current = (state.value as? AuthState.SignedIn)?.profile ?: return@withLock
        if (current.id == id) publish(remote.profile(id, current.email))
    }

    private fun publish(profile: UserProfile) {
        state.update { current ->
            if (current is AuthState.SignedIn && current.profile.id == profile.id)
                AuthState.SignedIn(profile.copy(email = current.profile.email)) else current
        }
    }

    override suspend fun signUp(email: String, password: String, displayName: String): AuthResult = attempt {
        val client = clients.get()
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
        val client = clients.get()
        client.auth.awaitInitialization()
        client.auth.signInWith(Email) { this.email = email; this.password = password }
        refreshIdentity()
    }

    override suspend fun resendConfirmation(email: String) = authAction {
        clients.get().auth.resendEmail(OtpType.Email.SIGNUP, email, redirectUrl = CALLBACK)
    }

    override suspend fun sendPasswordReset(email: String) = authAction {
        clients.get().auth.resetPasswordForEmail(email, redirectUrl = CALLBACK)
    }

    override suspend fun updatePassword(password: String) = authAction {
        clients.get().auth.updateUser { this.password = password }
        prefs.edit { it.remove(recoveryKey) }
    }

    override suspend fun cancelPasswordRecovery() = signOut()

    override fun dismissAuthLinkFailure() { linkFailed.value = false }

    override suspend fun continueAsGuest() {
        val auth = clients.initialized.value?.auth
        auth?.awaitInitialization()
        if (auth?.currentSessionOrNull() != null || auth?.sessionStatus?.value is SessionStatus.RefreshFailure ||
            state.value is AuthState.SignedIn
        ) signOut()
        prefs.edit { it[guestKey] = true }
        refreshIdentity()
    }

    override suspend fun signOut() {
        val client = if (state.value is AuthState.SignedIn) clients.get() else clients.initialized.value
        client?.auth?.let { auth ->
            auth.awaitInitialization()
            attempt { auth.signOut(SignOutScope.LOCAL) }
        }
        clearLocalSession()
    }

    private suspend fun clearLocalSession() {
        transition.withLock {
            prefs.edit { it.remove(guestKey); it.remove(recoveryKey) }
            val auth = clients.initialized.value?.auth
            if (auth != null) auth.clearSession()
            else withContext(Dispatchers.IO) { sessions.get().deleteSession() }
            activate(AuthState.SignedOut)
        }
    }

    override suspend fun deleteAccount() = authAction {
        clients.get().postgrest.rpc("delete_my_account")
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

    /**
     * Exchanges the `code` of a confirmation or reset link for a session. A reset link is remembered before the
     * session is imported, so the app goes straight to the new-password screen instead of passing through the map.
     * An expired or already used link comes back with an `error` instead; a link opened on another device fails the
     * exchange because the PKCE verifier stays on the device that asked for it. Both raise [authLinkFailed].
     */
    override fun handleDeepLink(uri: String): Boolean {
        val link = Uri.parse(uri)
        if (link.scheme != "nexusexpo" || link.encodedAuthority != "auth" || link.path != "/callback") return false
        val code = link.getQueryParameter("code")
        if (code == null) {
            if (link.getQueryParameter("error") == null && link.encodedFragment?.contains("error=") != true) return false
            linkFailed.value = true
            return true
        }
        scope.launch(Dispatchers.IO) {
            attempt {
                val auth = clients.get().auth
                auth.awaitInitialization()
                val session = auth.exchangeCodeForSession(code, saveSession = false)
                recoveryUserId(session.accessToken)?.let { id -> prefs.edit { it[recoveryKey] = id } }
                auth.importSession(session, source = SessionSource.External)
            }.onFailure { linkFailed.value = true }
        }
        return true
    }

    private suspend inline fun authAction(block: () -> Unit): AuthResult =
        attempt { block(); AuthResult.Success }.getOrElse { it.authFailure() }
}
