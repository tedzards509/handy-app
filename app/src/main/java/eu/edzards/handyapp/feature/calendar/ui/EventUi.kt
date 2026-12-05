package eu.edzards.handyapp.feature.calendar.ui

import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.isFilledSlot
import kotlinx.coroutines.delay
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor

@Composable
private fun rememberSkeletonFormatter(skeleton: String): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, skeleton) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale) }
}

private val is24Hour: Boolean
    @Composable get() = DateFormat.is24HourFormat(LocalContext.current)

val timeFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter(if (is24Hour) "Hm" else "hm")

/** Hour-only pattern ("3 PM", "15"), short enough for the grid's time column. */
val hourFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter(if (is24Hour) "H" else "h")
val dateFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter("yMMMd")
val dateTimeFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter(if (is24Hour) "yMMMdHm" else "yMMMdhm")
val monthFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter("yMMMM")
val dayMonthFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter("dMMM")
val weekdayFormatter: DateTimeFormatter
    @Composable get() = rememberSkeletonFormatter("EEE")

/** Current local time of [clock], refreshed every 30 seconds so "today" and "now" markers move on. */
@Composable
fun currentDateTime(clock: Clock): LocalDateTime {
    val now by produceState(LocalDateTime.now(clock), clock) {
        while (true) {
            delay(30_000)
            value = LocalDateTime.now(clock)
        }
    }
    return now
}

fun minutesFrom(origin: LocalDate, instant: Instant, zone: ZoneId): Int =
    Duration.between(origin.atStartOfDay(), instant.atZone(zone).toLocalDateTime()).toMinutes().toInt()

fun gridInstant(origin: LocalDate, minutes: Int, zone: ZoneId): Instant =
    origin.atStartOfDay().plusMinutes(minutes.toLong()).atZone(zone).toInstant()

fun Event.gridSpan(origin: LocalDate, zone: ZoneId) = GridSpan(minutesFrom(origin, start, zone), minutesFrom(origin, end, zone))

/** Whether the event covers any part of [date]; all-day events end exclusively at midnight. */
fun Event.occursOn(date: LocalDate, zone: ZoneId) =
    start < date.plusDays(1).atStartOfDay(zone).toInstant() && end > date.atStartOfDay(zone).toInstant()

/** Black or white, whichever reads better on [background]. */
fun onColorFor(background: Color) = if (background.luminance() > 0.5f) Color.Black else Color.White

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

private const val SHOWN_EVENTS = 3

/** The first few [events] as [row]s, then a "+N" count of the rest in [moreModifier]. */
@Composable
internal fun FirstEvents(events: List<Event>, moreModifier: Modifier = Modifier, row: @Composable (Event) -> Unit) {
    events.take(SHOWN_EVENTS).forEach { row(it) }
    if (events.size > SHOWN_EVENTS) {
        Text(
            stringResource(R.string.more_events, events.size - SHOWN_EVENTS),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = moreModifier,
        )
    }
}

private const val SLOT_ALPHA = 0.3f

/** Background and content color of an event block; open category slots are translucent. */
@Composable
fun eventFill(event: Event, color: Color): Pair<Color, Color> =
    if (event.kind == EventKind.SLOT && !event.isFilledSlot) {
        color.copy(alpha = SLOT_ALPHA) to MaterialTheme.colorScheme.onSurface
    } else {
        color to onColorFor(color)
    }

/**
 * Event block background in [color] with [shape]. A filled category slot is drawn as its activity overlaying the open
 * slot, shifted right by [ribbon] so the slot shows as a band on the left; content after this modifier is shifted too.
 * Put it after click handling so the band stays tappable.
 */
fun Modifier.eventBackground(event: Event, color: Color, shape: Shape, ribbon: Dp = 6.dp): Modifier =
    if (!event.isFilledSlot) {
        background(color, shape)
    } else {
        drawBehind {
            val shift = ribbon.toPx()
            drawOutline(shape.createOutline(size, layoutDirection, this), color.copy(alpha = SLOT_ALPHA))
            translate(left = shift) {
                drawOutline(shape.createOutline(Size(size.width - shift, size.height), layoutDirection, this), color)
            }
        }.padding(start = ribbon)
    }

@Composable
fun eventTimeText(event: Event, zone: ZoneId): String =
    if (event.allDay) {
        stringResource(R.string.all_day)
    } else {
        timeRangeText(event.start.atZone(zone), event.end.atZone(zone))
    }

@Composable
fun timeRangeText(start: TemporalAccessor, end: TemporalAccessor): String {
    val formatter = timeFormatter
    return stringResource(R.string.time_range, formatter.format(start), formatter.format(end))
}
