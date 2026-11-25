package com.nexus.expo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.feature.map.MapScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NexusTheme(darkTheme = isSystemInDarkTheme()) {
                MapScreen(onOpenImmersive = { _, _ -> }, onOpenSession = {})
            }
        }
    }
}
