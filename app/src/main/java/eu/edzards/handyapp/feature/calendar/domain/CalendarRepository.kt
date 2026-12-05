package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface CalendarRepository {
    fun observeCalendars(): Flow<List<Calendar>>
    suspend fun saveCalendar(calendar: Calendar)
    suspend fun deleteCalendar(id: String)

    /** Syncs SYSTEM and BIRTHDAYS calendar rows with the device providers the app has permission to read. */
    suspend fun refreshExternalCalendars()

    fun observeCategories(): Flow<List<Category>>
    suspend fun saveCategory(category: Category)
    suspend fun deleteCategory(id: String)

    /** Events overlapping [from, to) in visible calendars. */
    fun observeEvents(from: Instant, to: Instant): Flow<List<Event>>

    /** Local events overlapping [from, to) including hidden calendars and categories: notifications ignore visibility. */
    suspend fun notifiableEvents(from: Instant, to: Instant): List<Event>

    /** Local events in visible calendars whose title, description, location or activity contains [query], newest first. */
    fun searchEvents(query: String): Flow<List<Event>>
    suspend fun getEvent(id: String): Event?

    /** Events copied from a schedule template starting in [from, to), in any calendar. */
    suspend fun templateCopies(from: Instant, to: Instant): List<Event>
    suspend fun saveEvent(event: Event)
    suspend fun deleteEvent(id: String)
}
