package com.nexus.expo.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.expo.R
import com.nexus.expo.designsystem.component.ButtonTone
import com.nexus.expo.designsystem.component.EmptyState
import com.nexus.expo.designsystem.component.NexusButton
import com.nexus.expo.designsystem.theme.NexusTheme
import com.nexus.expo.model.user.ThemeMode

/** Keeps navigation closed until local preferences and the visitor database agree. */
@Composable
internal fun StartupScreen(destination: StartDestination, vm: AppViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    NexusTheme(darkTheme = dark, reduceMotion = settings.reduceMotion) {
        Box(Modifier.fillMaxSize().background(NexusTheme.colors.background).safeDrawingPadding(), contentAlignment = Alignment.Center) {
            if (destination == StartDestination.Error) {
                EmptyState(Icons.Rounded.ErrorOutline, stringResource(R.string.startup_error_title),
                    stringResource(R.string.startup_error_body)) {
                    NexusButton(stringResource(R.string.startup_retry), vm::retryStartup, tone = ButtonTone.Signal)
                }
            } else {
                CircularProgressIndicator()
            }
        }
    }
}
