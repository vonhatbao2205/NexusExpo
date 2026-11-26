package com.nexus.expo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.nexus.expo.core.JankReporter
import com.nexus.expo.core.MapFocusBus
import com.nexus.expo.navigation.AppViewModel
import com.nexus.expo.navigation.NexusApp
import com.nexus.expo.navigation.StartDestination
import com.nexus.expo.navigation.StartupScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()
    @Inject lateinit var focusBus: MapFocusBus

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val start = appViewModel.start
        splash.setKeepOnScreenCondition { start.value == StartDestination.Loading }
        if (BuildConfig.DEBUG) JankReporter.install(this, start)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val destination by start.collectAsStateWithLifecycle()
            ReportDrawnWhen { destination != StartDestination.Loading && destination != StartDestination.Error }
            when (destination) {
                StartDestination.Loading, StartDestination.Error -> StartupScreen(destination, appViewModel)
                else -> NexusApp(appViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Auth deep links (`nexusexpo://auth/...`) and notification taps that point at a session's room. */
    private fun handleIntent(intent: Intent?) {
        intent?.data?.toString()?.let { if (it.startsWith("nexusexpo://")) appViewModel.handleDeepLink(it) }
        (intent?.getStringExtra(EXTRA_OBJECT_ID) ?: intent?.getStringExtra(EXTRA_SESSION_ID))?.let(focusBus::show)
    }

    companion object {
        const val EXTRA_OBJECT_ID = "object_id"
        /** Set by session-reminder notifications (see SessionReminderScheduler). */
        const val EXTRA_SESSION_ID = "session_id"
    }
}
