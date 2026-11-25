package com.nexus.expo.data

import com.nexus.expo.model.user.BusySlot
import java.time.*
import java.time.temporal.ChronoUnit

internal object ExpoTime {
    private val first = LocalDate.of(2026, 12, 10)
    private val offset = ZoneOffset.ofHours(7)

    fun instant(day: Int, minutes: Int): Instant =
        first.plusDays(day - 1L).atStartOfDay().plusMinutes(minutes.toLong()).toInstant(offset)

    fun parse(value: String): Instant = OffsetDateTime.parse(value.replace(' ', 'T')).toInstant()

    fun slot(room: String, start: String, end: String): BusySlot {
        val from = parse(start).atOffset(offset)
        val until = parse(end)
        val midnight = from.toLocalDate().atStartOfDay().toInstant(offset)
        return BusySlot(room, ChronoUnit.DAYS.between(first, from.toLocalDate()).toInt() + 1,
            from.hour * 60 + from.minute, Duration.between(midnight, until).toMinutes().toInt(), false)
    }

    fun range(room: String, during: String): BusySlot {
        val (from, until) = during.removePrefix("[").removeSuffix(")").split(',', limit = 2)
        return slot(room, from.trim('"'), until.trim('"'))
    }
}
