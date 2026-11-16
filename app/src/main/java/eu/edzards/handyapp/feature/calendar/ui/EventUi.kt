package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
val monthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("LLLL yyyy")
val weekdayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE")

fun minutesFrom(origin: LocalDate, instant: Instant, zone: ZoneId): Int =
    Duration.between(origin.atStartOfDay(), instant.atZone(zone).toLocalDateTime()).toMinutes().toInt()

fun gridInstant(origin: LocalDate, minutes: Int, zone: ZoneId): Instant =
    origin.atStartOfDay().plusMinutes(minutes.toLong()).atZone(zone).toInstant()

fun Event.gridSpan(origin: LocalDate, zone: ZoneId) = GridSpan(minutesFrom(origin, start, zone), minutesFrom(origin, end, zone))

/** Whether the event covers any part of [date]; all-day events end exclusively at midnight. */
fun Event.occursOn(date: LocalDate, zone: ZoneId) =
    start < date.plusDays(1).atStartOfDay(zone).toInstant() && end > date.atStartOfDay(zone).toInstant()

fun contentColorFor(background: Color) = if (background.luminance() > 0.5f) Color.Black else Color.White

/** Event color: its category's, else its calendar's. */
@Composable
fun rememberEventColors(vm: CalendarViewModel): (Event) -> Color {
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    return rememberEventColors(calendars, categories)
}

@Composable
fun rememberEventColors(calendars: List<Calendar>, categories: List<Category>): (Event) -> Color {
    val fallback = MaterialTheme.colorScheme.primary
    return remember(calendars, categories, fallback) {
        val calendarColors = calendars.associate { it.id to it.color }
        val categoryColors = categories.associate { it.id to it.color }
        val colorOf: (Event) -> Color = { event -> (event.categoryId?.let(categoryColors::get) ?: calendarColors[event.calendarId])?.let(::Color) ?: fallback }
        colorOf
    }
}

/** Background and content color of an event block; category slots are translucent. */
@Composable
fun eventFill(event: Event, color: Color): Pair<Color, Color> =
    if (event.kind == EventKind.SLOT) color.copy(alpha = 0.3f) to MaterialTheme.colorScheme.onSurface else color to contentColorFor(color)

@Composable
fun eventTimeText(event: Event, zone: ZoneId): String =
    if (event.allDay) {
        stringResource(R.string.all_day)
    } else {
        "${event.start.atZone(zone).format(timeFormatter)} – ${event.end.atZone(zone).format(timeFormatter)}"
    }

@Composable
fun reminderText(minutes: Int): String = when {
    minutes == 0 -> stringResource(R.string.reminder_at_start)
    minutes % 1440 == 0 -> pluralStringResource(R.plurals.reminder_days, minutes / 1440, minutes / 1440)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.reminder_hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.reminder_minutes, minutes, minutes)
}

val REMINDER_PRESETS = listOf(0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)
