package eu.edzards.handyapp.feature.calendar.domain

import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/**
 * Assigns templates to weeks by copying their items into independent events. Re-assigning or clearing a week
 * removes the copies of its previous template, including edited ones; manually created events stay.
 */
class ApplyScheduleTemplate(private val schedules: ScheduleRepository, private val calendar: CalendarRepository) {

    /** [weeks] are Mondays; items without a calendar go into [defaultCalendarId]. */
    suspend fun assign(templateId: String, weeks: Collection<LocalDate>, defaultCalendarId: String, zone: ZoneId) {
        val items = schedules.observeItems(templateId).first()
        weeks.forEach { week ->
            removeCopies(week, zone)
            items.forEach { calendar.saveEvent(it.toEvent(week, zone, it.calendarId ?: defaultCalendarId)) }
            schedules.saveAssignment(WeekAssignment(week, templateId))
        }
    }

    suspend fun clear(weeks: Collection<LocalDate>, zone: ZoneId) {
        weeks.forEach { week ->
            removeCopies(week, zone)
            schedules.deleteAssignment(week)
        }
    }

    // shortcut: not one transaction, a crash mid-week leaves a partial copy; re-assigning the week repairs it.
    private suspend fun removeCopies(week: LocalDate, zone: ZoneId) =
        calendar.templateCopies(week.atStartOfDay(zone).toInstant(), week.plusWeeks(1).atStartOfDay(zone).toInstant())
            .forEach { calendar.deleteEvent(it.id) }
}
