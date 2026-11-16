package eu.edzards.handyapp.feature.calendar.ui

import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.isFilledSlot
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
/** Locale's hour-only pattern ("3 PM", "15"), short enough for the grid's time column. */
val hourFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), "j"))
val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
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

/** Background and content color of an event block; open category slots are translucent. */
@Composable
fun eventFill(event: Event, color: Color): Pair<Color, Color> =
    if (event.kind == EventKind.SLOT && !event.isFilledSlot) {
        color.copy(alpha = 0.3f) to MaterialTheme.colorScheme.onSurface
    } else {
        color to contentColorFor(color)
    }

/** Marks a filled category slot with a corner ribbon in [content] color; other events are unchanged. */
fun Modifier.slotRibbon(event: Event, content: Color, size: Dp = 10.dp): Modifier =
    if (!event.isFilledSlot) {
        this
    } else {
        drawWithContent {
            drawContent()
            val s = size.toPx()
            val path = Path().apply {
                moveTo(this@drawWithContent.size.width - s, 0f)
                lineTo(this@drawWithContent.size.width, 0f)
                lineTo(this@drawWithContent.size.width, s)
                close()
            }
            drawPath(path, content.copy(alpha = 0.7f))
        }
    }

@Composable
fun eventTimeText(event: Event, zone: ZoneId): String =
    if (event.allDay) {
        stringResource(R.string.all_day)
    } else {
        "${event.start.atZone(zone).format(timeFormatter)} – ${event.end.atZone(zone).format(timeFormatter)}"
    }
