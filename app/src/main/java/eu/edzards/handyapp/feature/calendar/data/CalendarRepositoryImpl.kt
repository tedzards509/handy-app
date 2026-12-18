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
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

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

    override suspend fun refreshExternalCalendars() {
        val readable = external.readableSources()
        if (readable.isEmpty()) return
        // Rows of a source without permission stay untouched: it offers nothing, which is not a removal.
        val stored = dao.getAllCalendarsIncludingDeleted().filter { it.source in readable }
        val (save, delete) = syncExternalCalendars(stored, external.calendars())
        save.forEach { saveCalendar(it) }
        delete.forEach { dao.deleteCalendar(it, clock.millis()) }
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
        val stored = dao.observeEvents((from - ALL_DAY_SLACK).toEpochMilli(), (to + ALL_DAY_SLACK).toEpochMilli())
        return combine(stored, observeCategories(), externalEvents) { local, categories, ext ->
            (local.map { it.toDomain() }.overlapping(from, to).forDisplay(categories) + ext).sortedBy { it.start }
        }
    }

    override suspend fun notifiableEvents(from: Instant, to: Instant): List<Event> {
        val categories = observeCategories().first().associateBy { it.id }
        return dao.getEventsIgnoringVisibility((from - ALL_DAY_SLACK).toEpochMilli(), (to + ALL_DAY_SLACK).toEpochMilli())
            .map { it.toDomain() }
            .overlapping(from, to)
            .map { it.resolveTitle(it.categoryId?.let(categories::get)) }
    }

    override suspend fun getEvent(id: String) = dao.getEvent(id)?.toDomain()?.let { event ->
        event.resolveTitle(observeCategories().first().firstOrNull { it.id == event.categoryId })
    }

    override fun observeDeadlines() = dao.observeDeadlines().map { list -> list.map { it.toDomain() } }

    override suspend fun templateCopies(from: Instant, to: Instant) =
        dao.getTemplateCopies((from - ALL_DAY_SLACK).toEpochMilli(), (to + ALL_DAY_SLACK).toEpochMilli())
            .map { it.toDomain() }
            .filter { it.start >= from && it.start < to }

    override suspend fun saveEvent(event: Event) = with(event) {
        dao.upsertEvent(
            EventEntity(
                id = id,
                calendarId = calendarId,
                title = title,
                description = description,
                location = location,
                startAt = start.stored(allDay),
                endAt = end.stored(allDay),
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

    // All-day events are dates, stored as UTC midnight (like the device calendar provider) so they keep their day in
    // any time zone. The domain keeps them at local midnight.
    private fun Instant.stored(allDay: Boolean) =
        (if (allDay) atZone(clock.zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant() else this).toEpochMilli()

    private fun Long.loaded(allDay: Boolean): Instant {
        val instant = Instant.ofEpochMilli(this)
        return if (allDay) instant.atOffset(ZoneOffset.UTC).toLocalDate().atStartOfDay(clock.zone).toInstant() else instant
    }

    private fun EventEntity.toDomain() = Event(
        id = id,
        calendarId = calendarId,
        title = title,
        description = description,
        location = location,
        start = startAt.loaded(allDay),
        end = endAt.loaded(allDay),
        allDay = allDay,
        kind = kind,
        categoryId = categoryId,
        activityIdeaId = activityIdeaId,
        activityTitle = activityTitle,
        templateItemId = templateItemId,
    )
}

/** How far a stored all-day time can lie from the local one: more than any UTC offset. */
private val ALL_DAY_SLACK = Duration.ofDays(1)

private fun List<Event>.overlapping(from: Instant, to: Instant) = filter { it.start < to && it.end > from }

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
