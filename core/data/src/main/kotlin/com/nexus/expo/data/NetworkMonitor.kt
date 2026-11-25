package com.nexus.expo.data

import android.content.Context
import android.net.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/** Observes validated Internet access on Android's default network. */
@Singleton
class NetworkMonitor @Inject constructor(@ApplicationContext context: Context, @ApplicationScope scope: CoroutineScope) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private fun online() = manager.getNetworkCapabilities(manager.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    /** Updated whenever the default network gains or loses validated Internet access. */
    val isOnline: StateFlow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            }
            override fun onLost(network: Network) { trySend(online()) }
        }
        manager.registerDefaultNetworkCallback(callback)
        trySend(online())
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.stateIn(scope, SharingStarted.Eagerly, online())
}
