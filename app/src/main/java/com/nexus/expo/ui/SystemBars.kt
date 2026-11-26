package com.nexus.expo.ui

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nexus.expo.designsystem.theme.NexusTheme

/**
 * Switches the status-bar icons to white while [overDarkContent] is true (hero images, the badge screen) and restores
 * the theme default when the caller leaves composition.
 */
@Composable
fun StatusBarOverDarkContent(overDarkContent: Boolean) {
    val view = LocalView.current
    val lightTheme = !NexusTheme.colors.isDark
    DisposableEffect(overDarkContent, lightTheme) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = lightTheme && !overDarkContent
        onDispose { controller?.isAppearanceLightStatusBars = lightTheme }
    }
}
