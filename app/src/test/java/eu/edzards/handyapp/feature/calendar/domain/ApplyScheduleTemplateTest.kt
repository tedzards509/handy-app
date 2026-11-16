package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class ApplyScheduleTemplateTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val monday = LocalDate.of(2026, 10, 19)
    private val lecture = ScheduleItem(
        templateId = "t",
        dayOfWeek = DayOfWeek.TUESDAY,
        start = LocalTime.of(10, 0),
        end = LocalTime.of(11, 30),
        title = "Lecture",
    )

    private fun local(event: Event) = event.start.atZone(zone).toLocalDateTime() to event.end.atZone(zone).toLocalDateTime()

    @Test
    fun `item copies onto its weekday across a DST change`() {
        // Clocks go back on Sunday 2026-10-25 in Berlin.
        val night = lecture.copy(dayOfWeek = DayOfWeek.SUNDAY, start = LocalTime.of(1, 0), end = LocalTime.of(4, 0))
        val event = night.toEvent(monday, zone, "c")
        assertEquals(LocalDateTime.of(2026, 10, 25, 1, 0) to LocalDateTime.of(2026, 10, 25, 4, 0), local(event))
        assertEquals(lecture.id, lecture.toEvent(monday, zone, "c").templateItemId)
    }

    @Test
    fun `end not after start wraps to the next day`() {
        val late = lecture.copy(dayOfWeek = DayOfWeek.SUNDAY, start = LocalTime.of(22, 0), end = LocalTime.MIDNIGHT)
        assertEquals(120, late.durationMinutes)
        assertEquals(LocalDateTime.of(2026, 10, 26, 0, 0), local(late.toEvent(monday, zone, "c")).second)
    }

    @Test
    fun `retimed clamps to the week and one day`() {
        val moved = lecture.retimed(MINUTES_PER_WEEK - 60, MINUTES_PER_WEEK + 120)
        assertEquals(DayOfWeek.SUNDAY, moved.dayOfWeek)
        assertEquals(LocalTime.of(23, 0), moved.start)
        assertEquals(180, moved.durationMinutes)
        val long = lecture.retimed(0, 3 * MINUTES_PER_DAY)
        assertEquals(MINUTES_PER_DAY, long.durationMinutes)
        assertEquals(MINUTES_PER_DAY + 9 * 60, lecture.retimed(MINUTES_PER_DAY + 9 * 60, MINUTES_PER_DAY + 10 * 60).startMinuteOfWeek)
    }

    @Test
    fun `assign copies items into each selected week and replaces earlier copies`() = runTest {
        val schedules = FakeSchedules(listOf(lecture, lecture.copy(id = "lab", dayOfWeek = DayOfWeek.FRIDAY, calendarId = "uni", kind = EventKind.SLOT)))
        val calendar = FakeCalendar()
        val manual = Event(calendarId = "c", title = "Dentist", start = at(monday, 9), end = at(monday, 10))
        calendar.saveEvent(manual)
        val apply = ApplyScheduleTemplate(schedules, calendar)
        val weeks = listOf(monday, monday.plusWeeks(2))

        apply.assign("t", weeks, "c", zone)
        apply.assign("t", weeks, "c", zone)

        assertEquals(5, calendar.events.size)
        assertEquals(listOf("c", "uni", "c", "uni"), calendar.copies().map { it.calendarId })
        assertEquals(weeks, schedules.assignments.keys.sorted())
        assertEquals(manual, calendar.events.getValue(manual.id))
    }

    @Test
    fun `copies are independent of the template and cleared with the week`() = runTest {
        val schedules = FakeSchedules(listOf(lecture))
        val calendar = FakeCalendar()
        val apply = ApplyScheduleTemplate(schedules, calendar)
        apply.assign("t", listOf(monday, monday.plusWeeks(1)), "c", zone)

        val copy = calendar.copies().first()
        calendar.saveEvent(copy.copy(title = "Moved", start = copy.start.plusSeconds(3600)))
        schedules.saveItem(lecture.copy(title = "Renamed"))
        assertEquals(listOf("Moved", "Lecture"), calendar.copies().map { it.title })

        apply.clear(listOf(monday), zone)
        assertEquals(listOf("Lecture"), calendar.copies().map { it.title })
        assertEquals(listOf(monday.plusWeeks(1)), schedules.assignments.keys.toList())
    }

    private fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant()
}

private class FakeSchedules(items: List<ScheduleItem>) : ScheduleRepository {
    private val items = MutableStateFlow(items.associateBy { it.id })
    val assignments = sortedMapOf<LocalDate, String>()
    override fun observeTemplates(): Flow<List<ScheduleTemplate>> = flowOf(emptyList())
    override suspend fun saveTemplate(template: ScheduleTemplate) = Unit
    override suspend fun deleteTemplate(id: String) = Unit
    override fun observeItems(templateId: String) = items.map { all -> all.values.filter { it.templateId == templateId } }
    override suspend fun saveItem(item: ScheduleItem) = items.update { it + (item.id to item) }
    override suspend fun deleteItem(id: String) = items.update { it - id }
    override fun observeAssignments(from: LocalDate, to: LocalDate) = flowOf(assignments.map { WeekAssignment(it.key, it.value) })
    override suspend fun saveAssignment(assignment: WeekAssignment) {
        assignments[assignment.weekStart] = assignment.templateId
    }
    override suspend fun deleteAssignment(weekStart: LocalDate) {
        assignments.remove(weekStart)
    }

    private fun <T> MutableStateFlow<T>.update(f: (T) -> T) {
        value = f(value)
    }
}

private class FakeCalendar : CalendarRepository {
    val events = linkedMapOf<String, Event>()
    fun copies() = events.values.filter { it.templateItemId != null }.sortedBy { it.start }
    override fun observeCalendars(): Flow<List<Calendar>> = flowOf(emptyList())
    override suspend fun saveCalendar(calendar: Calendar) = Unit
    override suspend fun deleteCalendar(id: String) = Unit
    override suspend fun refreshExternalCalendars() = Unit
    override fun observeCategories(): Flow<List<Category>> = flowOf(emptyList())
    override suspend fun saveCategory(category: Category) = Unit
    override suspend fun deleteCategory(id: String) = Unit
    override fun observeEvents(from: Instant, to: Instant): Flow<List<Event>> = flowOf(events.values.toList())
    override suspend fun notifiableEvents(from: Instant, to: Instant) = events.values.toList()
    override fun searchEvents(query: String): Flow<List<Event>> = flowOf(emptyList())
    override suspend fun getEvent(id: String) = events[id]
    override suspend fun saveEvent(event: Event) {
        events[event.id] = event
    }
    override suspend fun deleteEvent(id: String) {
        events.remove(id)
    }
    override suspend fun templateCopies(from: Instant, to: Instant) =
        events.values.filter { it.templateItemId != null && it.start >= from && it.start < to }
}
