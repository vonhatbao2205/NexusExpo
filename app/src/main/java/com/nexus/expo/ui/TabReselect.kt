package com.nexus.expo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter

enum class MainTab { Explore, Agenda, Exhibitors, You }

val LocalTabReselects = staticCompositionLocalOf<Flow<MainTab>> { emptyFlow() }

@Composable
fun OnTabReselected(tab: MainTab, action: suspend () -> Unit) {
    val events = LocalTabReselects.current
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(events, tab) {
        events.filter { it == tab }.collectLatest { currentAction() }
    }
}
