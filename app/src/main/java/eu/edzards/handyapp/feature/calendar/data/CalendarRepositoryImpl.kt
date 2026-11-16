package eu.edzards.handyapp.feature.calendar.data

import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class CalendarRepositoryImpl(
    db: AppDatabase,
    private val clock: Clock,
    private val external: ExternalCalendars,
) : CalendarRepository {
    private val dao = db.calendarDao()

    override fun observeCalendars() = dao.observeCalendars().map { list -> list.map { it.toDomain() } }

    override suspend fun saveCalendar(calendar: Calendar) = with(calendar) {
        dao.upsertCalendar(CalendarEntity(id, name, color, source, externalId, visible, clock.millis()))
    }

    override suspend fun deleteCalendar(id: String) = dao.deleteCalendar(id, clock.millis())

    override suspend fun refreshExternalCalendars() {
        val existing = dao.observeCalendars().first().filter { it.source != CalendarSource.LOCAL }.associateBy { it.id }
        val offered = external.calendars()
        // Keeps the user's visibility and color choices over the device's.
        offered.forEach { offer ->
            val kept = existing[offer.id]
            saveCalendar(offer.copy(visible = kept?.visible ?: true, color = kept?.color ?: offer.color))
        }
        (existing.keys - offered.map { it.id }.toSet()).forEach { deleteCalendar(it) }
    }

    override fun observeCategories() = dao.observeCategories().map { list -> list.map { it.toDomain() } }

    override suspend fun saveCategory(category: Category) =
        dao.upsertCategory(CategoryEntity(category.id, category.name, category.color, clock.millis()))

    override suspend fun deleteCategory(id: String) = dao.deleteCategory(id, clock.millis())

    override fun observeEvents(from: Instant, to: Instant) =
        combine(dao.observeEvents(from.toEpochMilli(), to.toEpochMilli()), dao.observeCalendars()) { local, calendars ->
            val shown = calendars.filter { it.visible && it.source != CalendarSource.LOCAL }.map { it.toDomain() }
            (local.map { it.toDomain() } + external.events(from, to, shown, ZoneId.systemDefault())).sortedBy { it.start }
        }

    override fun searchEvents(query: String) = dao.searchEvents(query).map { list -> list.map { it.toDomain() } }

    override suspend fun getEvent(id: String) = dao.getEvent(id)?.toDomain()

    override suspend fun templateCopies(from: Instant, to: Instant) =
        dao.getTemplateCopies(from.toEpochMilli(), to.toEpochMilli()).map { it.toDomain() }

    override suspend fun saveEvent(event: Event) = with(event) {
        dao.upsertEvent(
            EventEntity(
                id = id,
                calendarId = calendarId,
                title = title,
                description = description,
                startAt = start.toEpochMilli(),
                endAt = end.toEpochMilli(),
                allDay = allDay,
                kind = kind,
                categoryId = categoryId,
                activityIdeaId = activityIdeaId,
                templateItemId = templateItemId,
                updatedAt = clock.millis(),
            ),
        )
    }

    override suspend fun deleteEvent(id: String) = dao.deleteEvent(id, clock.millis())
}

private fun CalendarEntity.toDomain() = Calendar(id, name, color, source, externalId, visible)

private fun CategoryEntity.toDomain() = Category(id, name, color)

private fun EventEntity.toDomain() = Event(
    id = id,
    calendarId = calendarId,
    title = title,
    description = description,
    start = Instant.ofEpochMilli(startAt),
    end = Instant.ofEpochMilli(endAt),
    allDay = allDay,
    kind = kind,
    categoryId = categoryId,
    activityIdeaId = activityIdeaId,
    templateItemId = templateItemId,
)
