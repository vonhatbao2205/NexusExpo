package com.nexus.expo.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.nexus.expo.model.venue.ExpoDay
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** "09:05" from minutes since midnight. */
fun hhmm(min: Int): String = "%02d:%02d".format(min / 60, min % 60)

/** Localised parts of an expo day ("Thu"/"Th 5", 10, "Dec"/"thg 12"). */
data class DayParts(val weekday: String, val dayOfMonth: Int, val month: String)

@Composable
fun rememberDayParts(day: ExpoDay): DayParts {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return remember(day.dateIso, locale) {
        val date = LocalDate.parse(day.dateIso)
        DayParts(
            weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.titlecase(locale) },
            dayOfMonth = date.dayOfMonth,
            month = date.month.getDisplayName(TextStyle.SHORT, locale),
        )
    }
}
