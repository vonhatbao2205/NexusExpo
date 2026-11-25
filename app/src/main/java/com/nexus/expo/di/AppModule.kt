package com.nexus.expo.di

import com.nexus.expo.BuildConfig
import com.nexus.expo.data.SupabaseConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    /** Project URL + publishable key (safe to ship; every table is protected by RLS). */
    @Provides @Singleton
    fun supabaseConfig() = SupabaseConfig(url = BuildConfig.SUPABASE_URL, key = BuildConfig.SUPABASE_KEY)
}
