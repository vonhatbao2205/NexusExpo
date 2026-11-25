package com.nexus.expo.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.nexus.expo.model.repository.*
import com.nexus.expo.model.routing.RouteEngine
import com.nexus.expo.routing.RouteEngineFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.*
import javax.inject.Qualifier
import javax.inject.Singleton

/** Backend URL and publishable key supplied by the app build. */
data class SupabaseConfig(val url: String, val key: String)

/** Process-lifetime supervisor for repository state and account transitions. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope

/** Process-wide repository bindings for the expo app. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds abstract fun venue(impl: AssetVenueRepository): VenueRepository
    @Binds abstract fun auth(impl: AccountRepository): AuthRepository
    @Binds abstract fun settings(impl: VisitorSettings): SettingsRepository
    @Binds abstract fun plan(impl: VisitPlan): PlanRepository
    @Binds abstract fun favorites(impl: VisitorFavorites): FavoritesRepository
    @Binds abstract fun registrations(impl: SessionRegistrations): RegistrationRepository
    @Binds abstract fun rooms(impl: RoomReservations): RoomBookingRepository

    companion object {
        @Provides @Singleton @ApplicationScope fun scope() = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        @Provides @Singleton fun database(@ApplicationContext ctx: Context) =
            Room.databaseBuilder(ctx, NexusDatabase::class.java, "nexus-visitor.db").build()
        @Provides @Singleton fun store(@ApplicationContext ctx: Context, @ApplicationScope scope: CoroutineScope) =
            PreferenceDataStoreFactory.create(scope = scope) { ctx.preferencesDataStoreFile("visitor") }
        @Provides @Singleton fun routing(): RouteEngine = RouteEngineFactory.create()
        @Provides @Singleton fun client(config: SupabaseConfig) = createSupabaseClient(config.url, config.key) {
            httpEngine = OkHttp.create()
            install(Auth) {
                scheme = "nexusexpo"
                host = "auth"
                defaultRedirectUrl = CALLBACK
                flowType = FlowType.PKCE
            }
            install(Postgrest)
            install(Realtime)
        }
    }
}
