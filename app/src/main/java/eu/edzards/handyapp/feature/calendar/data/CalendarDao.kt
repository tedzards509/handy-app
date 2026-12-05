package eu.edzards.handyapp.feature.calendar.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CalendarDao {
    @Query("SELECT * FROM calendars WHERE deleted = 0 ORDER BY source, name COLLATE NOCASE")
    fun observeCalendars(): Flow<List<CalendarEntity>>

    /** Includes deleted rows so a device calendar that comes back keeps its settings. */
    @Query("SELECT * FROM calendars")
    suspend fun getAllCalendarsIncludingDeleted(): List<CalendarEntity>

    @Upsert
    suspend fun upsertCalendar(calendar: CalendarEntity)

    @Query("UPDATE calendars SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteCalendar(id: String, now: Long)

    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsertCategory(category: CategoryEntity)

    @Query("UPDATE categories SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteCategory(id: String, now: Long)

    @Query(
        """SELECT e.* FROM events e JOIN calendars c ON c.id = e.calendarId
        WHERE e.deleted = 0 AND c.deleted = 0 AND c.visible = 1 AND e.startAt < :to AND e.endAt > :from
        ORDER BY e.startAt""",
    )
    fun observeEvents(from: Long, to: Long): Flow<List<EventEntity>>

    @Query(
        """SELECT e.* FROM events e JOIN calendars c ON c.id = e.calendarId
        WHERE e.deleted = 0 AND c.deleted = 0 AND c.visible = 1
        AND (e.title LIKE '%' || :query || '%' ESCAPE '\' OR e.description LIKE '%' || :query || '%' ESCAPE '\'
        OR e.location LIKE '%' || :query || '%' ESCAPE '\' OR e.activityTitle LIKE '%' || :query || '%' ESCAPE '\')
        ORDER BY e.startAt DESC LIMIT 200""",
    )
    /** [query] must escape `\`, `%` and `_` with `\`. */
    fun searchEvents(query: String): Flow<List<EventEntity>>

    @Query(
        """SELECT e.* FROM events e JOIN calendars c ON c.id = e.calendarId
        WHERE e.deleted = 0 AND c.deleted = 0 AND e.startAt < :to AND e.endAt > :from""",
    )
    suspend fun getEventsIgnoringVisibility(from: Long, to: Long): List<EventEntity>

    @Query("SELECT * FROM events WHERE deleted = 0 AND templateItemId IS NOT NULL AND startAt >= :from AND startAt < :to")
    suspend fun getTemplateCopies(from: Long, to: Long): List<EventEntity>

    @Query("SELECT * FROM events WHERE deleted = 0 AND id = :id")
    suspend fun getEvent(id: String): EventEntity?

    @Upsert
    suspend fun upsertEvent(event: EventEntity)

    @Query("UPDATE events SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteEvent(id: String, now: Long)
}
