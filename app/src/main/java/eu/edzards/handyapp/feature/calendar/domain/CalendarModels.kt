package eu.edzards.handyapp.feature.calendar.domain

import eu.edzards.handyapp.core.newId
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * SYSTEM and BIRTHDAYS rows only store display settings; their events are read live from the providers. DEADLINES is
 * the built-in calendar of activity deadlines: local events, but its visibility is a user toggle.
 */
enum class CalendarSource { LOCAL, SYSTEM, BIRTHDAYS, DEADLINES }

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
    val visible: Boolean = true,
)

/**
 * SLOT is a time block reserved for a category. Filling it writes the accepted activity idea onto the slot
 * ([activityIdeaId], [activityTitle]) instead of creating a second event. DEADLINE is the all-day deadline of the
 * activity [activityIdeaId]; it is the only place the deadline date is stored.
 */
enum class EventKind { EVENT, SLOT, DEADLINE }

data class Event(
    val id: String = newId(),
    val calendarId: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val start: Instant,
    val end: Instant,
    val allDay: Boolean = false,
    val kind: EventKind = EventKind.EVENT,
    val categoryId: String? = null,
    val activityIdeaId: String? = null,
    val activityTitle: String? = null,
    val templateItemId: String? = null,
)

val Event.isFilledSlot get() = kind == EventKind.SLOT && activityTitle != null

/** A slot is titled by its activity once filled, else by its category's current name (kept if the category is gone). */
fun Event.resolveTitle(category: Category?) =
    if (kind == EventKind.SLOT) copy(title = activityTitle ?: category?.name ?: title) else this

/** Resolves slot titles and drops events whose category is hidden. */
fun List<Event>.forDisplay(categories: List<Category>): List<Event> {
    val byId = categories.associateBy { it.id }
    return mapNotNull { event ->
        val category = event.categoryId?.let(byId::get)
        if (category?.visible == false) null else event.resolveTitle(category)
    }
}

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
    val description: String = "",
    val location: String = "",
    /** Notification offsets in minutes before the start, copied to each event made from this item. */
    val notificationOffsets: List<Int> = emptyList(),
)

/** Applying a template copies its items into independent events (Event.templateItemId records the origin). */
data class WeekAssignment(
    val weekStart: LocalDate,
    val templateId: String,
)

/** Free text for a week, independent of its template assignment. */
data class WeekNote(
    val weekStart: LocalDate,
    val text: String,
)
