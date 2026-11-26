package com.nexus.expo.data

import android.content.Context
import android.net.*
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class ObservationTest {
    @Test fun joinAndRowBurstsCauseOneReadPlusOneTrailingReadDuringFetch() = runTest {
        var reads = 0
        val signals = Channel<Unit>(Channel.UNLIMITED)
        val observer = backgroundScope.launch {
            signals.receiveAsFlow().refreshOnChanges { reads++; delay(1000) }
        }
        repeat(30) { signals.send(Unit) }
        advanceTimeBy(251)
        assertEquals(1, reads)
        repeat(100) { signals.send(Unit) }
        advanceTimeBy(1500)
        assertEquals(2, reads)
        observer.cancelAndJoin()
        signals.send(Unit)
        advanceTimeBy(3000)
        assertEquals(2, reads)
    }

    @Test fun networkIsSampledAtStartupAndAnObsoleteCallbackCannotOverwriteDefault() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val shadow = shadowOf(manager)
        val network = requireNotNull(manager.activeNetwork)
        val validated = ShadowNetworkCapabilities.newInstance()
        shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadow.setNetworkCapabilities(network, validated)
        val prior = shadow.networkCallbacks.toSet()
        val scope = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
        val monitor = NetworkMonitor(context, scope)
        assertTrue(monitor.isOnline.value)
        runCurrent()
        val callback = (shadow.networkCallbacks - prior).single()
        shadow.setNetworkCapabilities(network, ShadowNetworkCapabilities.newInstance())
        callback.onCapabilitiesChanged(network, validated)
        runCurrent()
        assertFalse(monitor.isOnline.value)
        shadow.setNetworkCapabilities(network, validated)
        callback.onLost(network)
        runCurrent()
        assertTrue(monitor.isOnline.value)
        scope.cancel()
        runCurrent()
        assertEquals(prior, shadow.networkCallbacks)
    }
}
