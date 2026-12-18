package eu.edzards.handyapp.feature.calendar.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_templates WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeTemplates(): Flow<List<ScheduleTemplateEntity>>

    @Upsert
    suspend fun upsertTemplate(template: ScheduleTemplateEntity)

    @Query("UPDATE schedule_templates SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteTemplate(id: String, now: Long)

    @Query("SELECT * FROM schedule_items WHERE deleted = 0 AND templateId = :templateId ORDER BY dayOfWeek, startMinute")
    fun observeItems(templateId: String): Flow<List<ScheduleItemEntity>>

    @Upsert
    suspend fun upsertItem(item: ScheduleItemEntity)

    @Query("UPDATE schedule_items SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteItem(id: String, now: Long)

    @Query("SELECT * FROM week_assignments WHERE deleted = 0 AND weekStart BETWEEN :from AND :to ORDER BY weekStart")
    fun observeAssignments(from: LocalDate, to: LocalDate): Flow<List<WeekAssignmentEntity>>

    @Upsert
    suspend fun upsertAssignment(assignment: WeekAssignmentEntity)

    @Query("UPDATE week_assignments SET deleted = 1, updatedAt = :now WHERE weekStart = :weekStart")
    suspend fun deleteAssignment(weekStart: LocalDate, now: Long)

    @Query("SELECT * FROM week_notes WHERE deleted = 0 AND weekStart BETWEEN :from AND :to ORDER BY weekStart")
    fun observeWeekNotes(from: LocalDate, to: LocalDate): Flow<List<WeekNoteEntity>>

    @Upsert
    suspend fun upsertWeekNote(note: WeekNoteEntity)
}
