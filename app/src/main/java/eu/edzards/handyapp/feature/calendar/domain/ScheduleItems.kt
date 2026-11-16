package eu.edzards.handyapp.feature.calendar.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

const val MINUTES_PER_WEEK = 7 * MINUTES_PER_DAY

/** Minutes since Monday 00:00. */
val ScheduleItem.startMinuteOfWeek get() = (dayOfWeek.value - 1) * MINUTES_PER_DAY + start.toSecondOfDay() / 60

/** An [ScheduleItem.end] not after its start lies on the next day. */
val ScheduleItem.durationMinutes get() =
    ((end.toSecondOfDay() - start.toSecondOfDay()) / 60).let { if (it <= 0) it + MINUTES_PER_DAY else it }

/** Independent event copy of this item in the week starting at [weekStart] (a Monday). */
fun ScheduleItem.toEvent(weekStart: LocalDate, zone: ZoneId, calendarId: String): Event {
    val start = weekStart.atStartOfDay().plusMinutes(startMinuteOfWeek.toLong())
    return Event(
        calendarId = calendarId,
        title = title,
        start = start.atZone(zone).toInstant(),
        end = start.plusMinutes(durationMinutes.toLong()).atZone(zone).toInstant(),
        kind = kind,
        categoryId = categoryId,
        templateItemId = id,
    )
}

/** Moves the item to [startMinute, endMinute) counted from Monday 00:00, kept inside the week and at most a day long. */
fun ScheduleItem.retimed(startMinute: Int, endMinute: Int): ScheduleItem {
    val start = startMinute.coerceIn(0, MINUTES_PER_WEEK - 1)
    val duration = (endMinute - startMinute).coerceIn(1, MINUTES_PER_DAY)
    return copy(
        dayOfWeek = DayOfWeek.of(start / MINUTES_PER_DAY + 1),
        start = minuteOfDay(start),
        end = minuteOfDay(start + duration),
    )
}

private fun minuteOfDay(minuteOfWeek: Int) = LocalTime.ofSecondOfDay(minuteOfWeek % MINUTES_PER_DAY * 60L)
