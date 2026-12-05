package eu.edzards.handyapp.feature.calendar.data

import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.forDisplay
import eu.edzards.handyapp.feature.calendar.domain.resolveTitle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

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
        val readable = external.readableSources()
        if (readable.isEmpty()) return
        // Rows of a source without permission stay untouched: it offers nothing, which is not a removal.
        val stored = dao.getAllCalendarsIncludingDeleted().filter { it.source in readable }
        val (save, delete) = syncExternalCalendars(stored, external.calendars())
        save.forEach { saveCalendar(it) }
        delete.forEach { deleteCalendar(it) }
    }

    override fun observeCategories() = dao.observeCategories().map { list -> list.map { it.toDomain() } }

    override suspend fun saveCategory(category: Category) =
        with(category) { dao.upsertCategory(CategoryEntity(id, name, color, visible, clock.millis())) }

    override suspend fun deleteCategory(id: String) = dao.deleteCategory(id, clock.millis())

    override fun observeEvents(from: Instant, to: Instant): Flow<List<Event>> {
        // Device providers are queried only when the shown external calendars change, not on every local edit.
        val externalEvents = dao.observeCalendars()
            .map { list -> list.filter { it.visible && it.source != CalendarSource.LOCAL }.map { it.toDomain() } }
            .distinctUntilChanged()
            .map { shown -> external.events(from, to, shown, clock.zone) }
        return combine(dao.observeEvents(from.toEpochMilli(), to.toEpochMilli()), observeCategories(), externalEvents) { local, categories, ext ->
            (local.map { it.toDomain() }.forDisplay(categories) + ext).sortedBy { it.start }
        }
    }

    override suspend fun notifiableEvents(from: Instant, to: Instant): List<Event> {
        val categories = observeCategories().first().associateBy { it.id }
        return dao.getEventsIgnoringVisibility(from.toEpochMilli(), to.toEpochMilli())
            .map { it.toDomain().let { event -> event.resolveTitle(event.categoryId?.let(categories::get)) } }
    }

    override fun searchEvents(query: String): Flow<List<Event>> {
        val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return combine(dao.searchEvents(escaped), observeCategories()) { list, categories ->
            list.map { it.toDomain() }.forDisplay(categories)
        }
    }

    override suspend fun getEvent(id: String) = dao.getEvent(id)?.toDomain()?.let { event ->
        event.resolveTitle(observeCategories().first().firstOrNull { it.id == event.categoryId })
    }

    override suspend fun templateCopies(from: Instant, to: Instant) =
        dao.getTemplateCopies(from.toEpochMilli(), to.toEpochMilli()).map { it.toDomain() }

    override suspend fun saveEvent(event: Event) = with(event) {
        dao.upsertEvent(
            EventEntity(
                id = id,
                calendarId = calendarId,
                title = title,
                description = description,
                location = location,
                startAt = start.toEpochMilli(),
                endAt = end.toEpochMilli(),
                allDay = allDay,
                kind = kind,
                categoryId = categoryId,
                activityIdeaId = activityIdeaId,
                activityTitle = activityTitle,
                templateItemId = templateItemId,
                updatedAt = clock.millis(),
            ),
        )
    }

    override suspend fun deleteEvent(id: String) = dao.deleteEvent(id, clock.millis())
}

/**
 * Calendars to save and ids to delete so the [stored] external rows match [offered]. Saves keep the user's visibility
 * and color, also for a removed calendar that comes back, and are only returned when something changed.
 */
internal fun syncExternalCalendars(stored: List<CalendarEntity>, offered: List<Calendar>): Pair<List<Calendar>, List<String>> {
    val byId = stored.associateBy { it.id }
    val save = offered.mapNotNull { offer ->
        val row = byId[offer.id]
        val merged = offer.copy(visible = row?.visible ?: true, color = row?.color ?: offer.color)
        merged.takeIf { row == null || row.deleted || row.toDomain() != merged }
    }
    val offeredIds = offered.map { it.id }.toSet()
    return save to stored.filter { !it.deleted && it.id !in offeredIds }.map { it.id }
}

private fun CalendarEntity.toDomain() = Calendar(id, name, color, source, externalId, visible)

private fun CategoryEntity.toDomain() = Category(id, name, color, visible)

private fun EventEntity.toDomain() = Event(
    id = id,
    calendarId = calendarId,
    title = title,
    description = description,
    location = location,
    start = Instant.ofEpochMilli(startAt),
    end = Instant.ofEpochMilli(endAt),
    allDay = allDay,
    kind = kind,
    categoryId = categoryId,
    activityIdeaId = activityIdeaId,
    activityTitle = activityTitle,
    templateItemId = templateItemId,
)
