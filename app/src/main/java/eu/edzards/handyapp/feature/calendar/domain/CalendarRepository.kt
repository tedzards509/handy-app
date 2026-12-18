package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.Instant

interface CalendarRepository {
    fun observeCalendars(): Flow<List<Calendar>>
    suspend fun saveCalendar(calendar: Calendar)

    /** Syncs SYSTEM and BIRTHDAYS calendar rows with the device providers the app has permission to read. */
    suspend fun refreshExternalCalendars()

    fun observeCategories(): Flow<List<Category>>
    suspend fun saveCategory(category: Category)
    suspend fun deleteCategory(id: String)

    /** Local events overlapping [from, to) in visible categories, plus events of shown device calendars. */
    fun observeEvents(from: Instant, to: Instant): Flow<List<Event>>

    /** Local events overlapping [from, to) including hidden calendars and categories: notifications ignore visibility. */
    suspend fun notifiableEvents(from: Instant, to: Instant): List<Event>

    suspend fun getEvent(id: String): Event?

    /** DEADLINE events in any calendar, including hidden ones. */
    fun observeDeadlines(): Flow<List<Event>>

    /** Events copied from a schedule template starting in [from, to), in any calendar. */
    suspend fun templateCopies(from: Instant, to: Instant): List<Event>
    suspend fun saveEvent(event: Event)
    suspend fun deleteEvent(id: String)
}

/** Where new local events go: the implicit own calendar (the first local one; older data may hold several). */
fun List<Calendar>.defaultLocal(): Calendar? = firstOrNull { it.source == CalendarSource.LOCAL }

/** Fixed, so two synced devices create the same row. */
const val OWN_CALENDAR_ID = "local"

/** [defaultLocal], creating a local calendar named [name] when there is none. */
suspend fun CalendarRepository.defaultLocalCalendarId(name: String, color: Int): String =
    observeCalendars().first().defaultLocal()?.id ?: Calendar(id = OWN_CALENDAR_ID, name = name, color = color).also { saveCalendar(it) }.id

const val DEADLINES_CALENDAR_ID = "deadlines"

/** The built-in deadlines calendar, created named [name] when missing; never the [defaultLocal] one. */
suspend fun CalendarRepository.deadlinesCalendarId(name: String, color: Int): String {
    if (observeCalendars().first().none { it.id == DEADLINES_CALENDAR_ID }) {
        saveCalendar(Calendar(DEADLINES_CALENDAR_ID, name, color, CalendarSource.DEADLINES))
    }
    return DEADLINES_CALENDAR_ID
}
