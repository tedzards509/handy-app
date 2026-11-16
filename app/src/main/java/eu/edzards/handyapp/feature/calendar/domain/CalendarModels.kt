package eu.edzards.handyapp.feature.calendar.domain

import eu.edzards.handyapp.core.newId
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** SYSTEM and BIRTHDAYS rows only store display settings; their events are read live from the providers. */
enum class CalendarSource { LOCAL, SYSTEM, BIRTHDAYS }

data class Calendar(
    val id: String = newId(),
    val name: String,
    val color: Int,
    val source: CalendarSource = CalendarSource.LOCAL,
    val externalId: String? = null,
    val visible: Boolean = true,
)

data class Category(
    val id: String = newId(),
    val name: String,
    val color: Int,
)

/** SLOT is a time block reserved for a category, to be filled with an activity suggestion. */
enum class EventKind { EVENT, SLOT }

data class Event(
    val id: String = newId(),
    val calendarId: String,
    val title: String,
    val description: String = "",
    val start: Instant,
    val end: Instant,
    val allDay: Boolean = false,
    val kind: EventKind = EventKind.EVENT,
    val categoryId: String? = null,
    val activityIdeaId: String? = null,
    val templateItemId: String? = null,
)

data class ScheduleTemplate(
    val id: String = newId(),
    val name: String,
)

data class ScheduleItem(
    val id: String = newId(),
    val templateId: String,
    val dayOfWeek: DayOfWeek,
    val start: LocalTime,
    val end: LocalTime,
    val kind: EventKind = EventKind.EVENT,
    val title: String = "",
    val categoryId: String? = null,
    val calendarId: String? = null,
)

/** Applying a template copies its items into independent events (Event.templateItemId records the origin). */
data class WeekAssignment(
    val weekStart: LocalDate,
    val templateId: String,
)
