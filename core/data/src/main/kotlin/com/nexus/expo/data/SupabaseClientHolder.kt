package com.nexus.expo.data

import io.github.jan.supabase.SupabaseClient
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Constructs the SDK on IO when the first remote operation needs it. */
@Singleton
internal class SupabaseClientHolder @Inject constructor(private val factory: Provider<SupabaseClient>) {
    private val lock = Mutex()
    private val client = MutableStateFlow<SupabaseClient?>(null)
    val initialized = client.asStateFlow()

    suspend fun get(): SupabaseClient = client.value ?: withContext(Dispatchers.IO) {
        lock.withLock { client.value ?: factory.get().also { client.value = it } }
    }
}
