package com.nexus.expo.core

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "Show on map" requests coming from other screens (agenda, exhibitor directory, session detail,
 * notifications). The Explore screen consumes a request by flying the camera to the object.
 */
@Singleton
class MapFocusBus @Inject constructor() {
    private val _request = MutableStateFlow<String?>(null)
    val request: StateFlow<String?> = _request.asStateFlow()

    /** Increases on every request so the tab shell can switch to the map even after the request was consumed. */
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun show(objectId: String) {
        _request.value = objectId
        _revision.value++
    }
    fun consume() { _request.value = null }
}
