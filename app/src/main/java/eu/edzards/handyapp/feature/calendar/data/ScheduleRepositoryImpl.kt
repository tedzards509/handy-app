package eu.edzards.handyapp.feature.calendar.data

import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.calendar.domain.ScheduleItem
import eu.edzards.handyapp.feature.calendar.domain.ScheduleRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.WeekAssignment
import eu.edzards.handyapp.feature.calendar.domain.WeekNote
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class ScheduleRepositoryImpl(db: AppDatabase, private val clock: Clock) : ScheduleRepository {
    private val dao = db.scheduleDao()

    override fun observeTemplates() =
        dao.observeTemplates().map { list -> list.map { ScheduleTemplate(it.id, it.name) } }

    override suspend fun saveTemplate(template: ScheduleTemplate) =
        dao.upsertTemplate(ScheduleTemplateEntity(template.id, template.name, clock.millis()))

    override suspend fun deleteTemplate(id: String) = dao.deleteTemplate(id, clock.millis())

    override fun observeItems(templateId: String) =
        dao.observeItems(templateId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveItem(item: ScheduleItem) = with(item) {
        dao.upsertItem(
            ScheduleItemEntity(
                id = id,
                templateId = templateId,
                dayOfWeek = dayOfWeek.value,
                startMinute = start.toSecondOfDay() / 60,
                endMinute = end.toSecondOfDay() / 60,
                kind = kind,
                title = title,
                categoryId = categoryId,
                calendarId = calendarId,
                description = description,
                location = location,
                notificationOffsets = notificationOffsets.joinToString(","),
                updatedAt = clock.millis(),
            ),
        )
    }

    override suspend fun deleteItem(id: String) = dao.deleteItem(id, clock.millis())

    override fun observeAssignments(from: LocalDate, to: LocalDate) =
        dao.observeAssignments(from, to).map { list -> list.map { WeekAssignment(it.weekStart, it.templateId) } }

    override suspend fun saveAssignment(assignment: WeekAssignment) = dao.upsertAssignment(
        WeekAssignmentEntity(
            id = assignment.weekStart.toString(),
            weekStart = assignment.weekStart,
            templateId = assignment.templateId,
            updatedAt = clock.millis(),
        ),
    )

    override suspend fun deleteAssignment(weekStart: LocalDate) = dao.deleteAssignment(weekStart, clock.millis())

    override fun observeWeekNotes(from: LocalDate, to: LocalDate) =
        dao.observeWeekNotes(from, to).map { list -> list.map { WeekNote(it.weekStart, it.text) } }

    override suspend fun saveWeekNote(note: WeekNote) =
        dao.upsertWeekNote(WeekNoteEntity(note.weekStart.toString(), note.weekStart, note.text, clock.millis()))
}

private fun ScheduleItemEntity.toDomain() = ScheduleItem(
    id = id,
    templateId = templateId,
    dayOfWeek = DayOfWeek.of(dayOfWeek),
    start = LocalTime.ofSecondOfDay(startMinute * 60L),
    end = LocalTime.ofSecondOfDay(endMinute * 60L),
    kind = kind,
    title = title,
    categoryId = categoryId,
    calendarId = calendarId,
    description = description,
    location = location,
    notificationOffsets = notificationOffsets.split(",").mapNotNull { it.toIntOrNull() },
)
