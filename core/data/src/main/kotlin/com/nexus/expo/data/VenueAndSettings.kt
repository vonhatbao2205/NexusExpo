package com.nexus.expo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import com.nexus.expo.model.repository.SettingsRepository
import com.nexus.expo.model.repository.VenueRepository
import com.nexus.expo.model.user.AppSettings
import com.nexus.expo.model.user.ThemeMode
import com.nexus.expo.model.venue.Venue
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.channels.Channel
import java.io.InputStream
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Loads the app's catalogue asset once, outside the UI thread. */
@Singleton
class AssetVenueRepository internal constructor(openAsset: () -> InputStream) : VenueRepository {
    /** Opens the venue catalogue packaged by the application. */
    @Inject constructor(@ApplicationContext context: Context) : this({
        context.assets.open("venue/nexus_expo_2026.json")
    })

    private val json = Json { ignoreUnknownKeys = true }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val catalogue = lazy {
        openAsset().use { json.decodeFromStream<Venue>(it) }.apply {
            zoneById
            objectById
            exhibitorById
            sessionById
            speakerById
            sessionsByObject
        }
    }

    override suspend fun venue(): Venue = if (catalogue.isInitialized()) catalogue.value
        else withContext(Dispatchers.IO) { catalogue.value }
}

internal val guestKey = booleanPreferencesKey("guest")
/** Id of the visitor a password-reset link signed in, kept until they choose a new password. */
internal val recoveryKey = stringPreferencesKey("password_recovery_user")

@Singleton
internal class VisitorSettings @Inject constructor(
    private val store: DataStore<Preferences>, @ApplicationScope scope: CoroutineScope,
) : SettingsRepository {
    private val theme = stringPreferencesKey("theme")
    private val onboarding = booleanPreferencesKey("onboarding")
    private val reminders = booleanPreferencesKey("reminders")
    private val lead = intPreferencesKey("lead")
    private val accessible = booleanPreferencesKey("step_free")
    private val speed = floatPreferencesKey("walking_speed")
    private val motion = booleanPreferencesKey("reduce_motion")
    private val defaults = AppSettings()

    private fun read(p: Preferences) = AppSettings(
        ThemeMode.entries.find { it.name == p[theme] } ?: defaults.themeMode,
        p[onboarding] ?: defaults.onboardingDone, p[reminders] ?: defaults.remindersEnabled,
        p[lead] ?: defaults.reminderLeadMin, p[accessible] ?: defaults.stepFreeRoutes,
        p[speed] ?: defaults.walkingSpeedMPerMin, p[motion] ?: defaults.reduceMotion,
    )

    val persisted = store.data.map(::read).distinctUntilChanged()
    private val current = MutableStateFlow(defaults)
    override val settings = current.asStateFlow()
    private val snapshots = MutableStateFlow<Result<Preferences>?>(null)
    val preferences = snapshots.filterNotNull().map { it.getOrThrow() }
    private val retry = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            store.data.onEach {
                current.value = read(it)
                snapshots.value = Result.success(it)
            }.retryWhen { error, _ ->
                if (error !is Exception || error is CancellationException) throw error
                snapshots.value = Result.failure(error)
                retry.receive()
                true
            }.collect()
        }
    }

    fun retryRead() {
        if (snapshots.value?.isFailure == true) {
            snapshots.value = null
            retry.trySend(Unit)
        }
    }

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { p ->
            val next = transform(read(p))
            p[theme] = next.themeMode.name
            p[onboarding] = next.onboardingDone
            p[reminders] = next.remindersEnabled
            p[lead] = next.reminderLeadMin
            p[accessible] = next.stepFreeRoutes
            p[speed] = next.walkingSpeedMPerMin
            p[motion] = next.reduceMotion
        }
    }
}
