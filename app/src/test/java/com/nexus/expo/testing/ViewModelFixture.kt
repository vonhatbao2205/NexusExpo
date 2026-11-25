package com.nexus.expo.testing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before

/** Gives viewModelScope the runTest scheduler and disposes models before restoring Main. */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ViewModelFixture {
    private val models = mutableListOf<ViewModel>()

    @Before fun setMain() = Dispatchers.setMain(StandardTestDispatcher())

    @After fun tearDown() {
        models.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    protected fun <T : ViewModel> track(model: T): T = model.also { models.add(it) }

    protected fun TestScope.subscribe(state: StateFlow<*>) {
        backgroundScope.launch { state.collect {} }
    }
}

// Map state and tours use the real Default dispatcher. Keep the deadline on wall time too.
internal suspend fun <T : Any> StateFlow<T?>.awaitState(predicate: (T) -> Boolean = { true }): T =
    withContext(Dispatchers.Default) { withTimeout(5_000) { filterNotNull().first(predicate) } }
