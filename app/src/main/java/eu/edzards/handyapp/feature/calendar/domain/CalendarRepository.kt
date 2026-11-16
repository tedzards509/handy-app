package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface CalendarRepository {
    fun observeCalendars(): Flow<List<Calendar>>
    suspend fun saveCalendar(calendar: Calendar)
    suspend fun deleteCalendar(id: String)

    fun observeCategories(): Flow<List<Category>>
    suspend fun saveCategory(category: Category)
    suspend fun deleteCategory(id: String)

    /** Events overlapping [from, to) in visible calendars. */
    fun observeEvents(from: Instant, to: Instant): Flow<List<Event>>
    suspend fun getEvent(id: String): Event?
    suspend fun saveEvent(event: Event)
    suspend fun deleteEvent(id: String)
}
