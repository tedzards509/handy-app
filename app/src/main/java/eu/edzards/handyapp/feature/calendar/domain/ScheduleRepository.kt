package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface ScheduleRepository {
    fun observeTemplates(): Flow<List<ScheduleTemplate>>
    suspend fun saveTemplate(template: ScheduleTemplate)
    suspend fun deleteTemplate(id: String)

    fun observeItems(templateId: String): Flow<List<ScheduleItem>>
    suspend fun saveItem(item: ScheduleItem)
    suspend fun deleteItem(id: String)

    fun observeAssignments(from: LocalDate, to: LocalDate): Flow<List<WeekAssignment>>
    suspend fun saveAssignment(assignment: WeekAssignment)
    suspend fun deleteAssignment(weekStart: LocalDate)

    fun observeWeekNotes(from: LocalDate, to: LocalDate): Flow<List<WeekNote>>
    suspend fun saveWeekNote(note: WeekNote)
}
