package com.nexus.expo.feature.main

import androidx.lifecycle.ViewModel
import com.nexus.expo.core.MapFocusBus
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class MainShellViewModel @Inject constructor(private val bus: MapFocusBus) : ViewModel() {
    val revision = bus.revision
    fun showOnMap(objectId: String) = bus.show(objectId)
}
