package eu.edzards.handyapp.feature.calendar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import java.time.LocalDate

@Entity(tableName = "calendars")
data class CalendarEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: Int,
    val source: CalendarSource,
    val externalId: String?,
    val visible: Boolean,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: Int,
    val visible: Boolean,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** [startAt]/[endAt] are epoch millis. */
@Entity(tableName = "events", indices = [Index("calendarId"), Index("startAt"), Index("categoryId")])
data class EventEntity(
    @PrimaryKey val id: String,
    val calendarId: String,
    val title: String,
    val description: String,
    val location: String,
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean,
    val kind: EventKind,
    val categoryId: String?,
    val activityIdeaId: String?,
    val activityTitle: String?,
    val templateItemId: String?,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "schedule_templates")
data class ScheduleTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** [dayOfWeek] is ISO (1 = Monday), [startMinute]/[endMinute] are minutes since midnight. */
@Entity(tableName = "schedule_items", indices = [Index("templateId")])
data class ScheduleItemEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val dayOfWeek: Int,
    val startMinute: Int,
    val endMinute: Int,
    val kind: EventKind,
    val title: String,
    val categoryId: String?,
    val calendarId: String?,
    val description: String,
    val location: String,
    /** Comma-separated minutes before the start. */
    val notificationOffsets: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** id is the ISO week start date (Monday), so a week has at most one assignment. */
@Entity(tableName = "week_assignments", indices = [Index("weekStart")])
data class WeekAssignmentEntity(
    @PrimaryKey val id: String,
    val weekStart: LocalDate,
    val templateId: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** id is the ISO week start date (Monday); kept apart from the assignment so it survives applying and clearing. */
@Entity(tableName = "week_notes", indices = [Index("weekStart")])
data class WeekNoteEntity(
    @PrimaryKey val id: String,
    val weekStart: LocalDate,
    val text: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)
