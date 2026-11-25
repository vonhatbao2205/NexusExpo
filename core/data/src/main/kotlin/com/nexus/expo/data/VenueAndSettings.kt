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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Loads the app's catalogue asset once, outside the UI thread. */
@Singleton
class AssetVenueRepository @Inject constructor(@ApplicationContext private val context: Context) : VenueRepository {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private var cached: Venue? = null

    override suspend fun venue(): Venue = mutex.withLock {
        cached ?: withContext(Dispatchers.Default) {
            val text = context.assets.open("venue/nexus_expo_2026.json").bufferedReader().use { it.readText() }
            json.decodeFromString<Venue>(text)
        }.also { cached = it }
    }
}

internal val guestKey = booleanPreferencesKey("guest")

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
    override val settings = persisted.stateIn(scope, SharingStarted.Eagerly, defaults)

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
