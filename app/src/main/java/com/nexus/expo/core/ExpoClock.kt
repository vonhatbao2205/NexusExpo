package com.nexus.expo.core

import com.nexus.expo.model.venue.ExpoDay
import kotlinx.coroutines.Job
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** A moment of the expo: day index (1-based) and minutes since local midnight. */
data class ExpoTime(val day: Int, val minute: Int, val simulated: Boolean) {
    val label: String get() = "%02d:%02d".format(minute / 60, minute % 60)
    val isEvening: Boolean get() = minute >= EVENING_MIN

    companion object {
        const val EVENING_MIN = 18 * 60 + 30
        const val FLOOR_CLOSES_MIN = 19 * 60
    }
}

/**
 * The single clock every screen uses for "now". During the real event dates it follows the wall clock
 * in the venue's timezone; otherwise it runs in **preview mode** at a simulated time that the visitor can
 * scrub with the time slider ("What's happening at 14:00?").
 */
@Singleton
class ExpoClock @Inject constructor() {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    @Volatile private var days: List<ExpoDay> = emptyList()
    private val _time = MutableStateFlow(ExpoTime(day = 1, minute = 10 * 60 + 40, simulated = true))
    val time: StateFlow<ExpoTime> = _time.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var ticker: Job? = null

    @Synchronized
    fun attach(expoDays: List<ExpoDay>) {
        if (days.isNotEmpty() || expoDays.isEmpty()) return
        days = expoDays
        resumeLive()
    }

    /** Wall-clock expo time, or null when today is not an expo day. */
    private fun realTime(now: ZonedDateTime = ZonedDateTime.now(zone)): ExpoTime? {
        val day = days.firstOrNull { LocalDate.parse(it.dateIso) == now.toLocalDate() } ?: return null
        return ExpoTime(day.index, now.hour * 60 + now.minute, simulated = false)
    }

    val isEventLive: Boolean get() = realTime() != null

    @Synchronized
    fun setSimulated(day: Int, minute: Int) {
        ticker?.cancel()
        ticker = null
        _time.value = ExpoTime(day.coerceIn(1, days.size.coerceAtLeast(1)), minute.coerceIn(0, 24 * 60 - 1), simulated = true)
    }

    @Synchronized
    fun resumeLive() {
        _time.value = realTime() ?: return
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (true) {
                val now = ZonedDateTime.now(zone)
                delay((60_000L - now.second * 1000L - now.nano / 1_000_000))
                synchronized(this@ExpoClock) {
                    if (_time.value.simulated || ticker !== coroutineContext[Job]) return@launch
                    val live = realTime()
                    if (live == null) {
                        _time.value = _time.value.copy(simulated = true)
                        return@launch
                    }
                    _time.value = live
                }
            }
        }
    }
}
