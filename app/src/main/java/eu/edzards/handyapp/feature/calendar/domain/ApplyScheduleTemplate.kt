package eu.edzards.handyapp.feature.calendar.domain

import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId

/**
 * Assigns templates to weeks by copying their items into independent events. Re-assigning or clearing a week
 * removes the copies of its previous template, including edited ones; manually created events stay. Copies get the
 * item's notification rules and are armed.
 */
class ApplyScheduleTemplate(
    private val schedules: ScheduleRepository,
    private val calendar: CalendarRepository,
    private val rules: NotificationRuleRepository,
    private val notifier: EventNotifier,
) {

    /** [weeks] are Mondays; items without a calendar go into [defaultCalendarId]. */
    suspend fun assign(templateId: String, weeks: Collection<LocalDate>, defaultCalendarId: String, zone: ZoneId) {
        val items = schedules.observeItems(templateId).first()
        weeks.forEach { week ->
            removeCopies(week, zone)
            items.forEach { item ->
                val event = item.toEvent(week, zone, item.calendarId ?: defaultCalendarId)
                calendar.saveEvent(event)
                if (item.notificationOffsets.isNotEmpty()) {
                    item.notificationOffsets.distinct().forEach {
                        rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = event.id, minutesBefore = it))
                    }
                    notifier.schedule(event)
                }
            }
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
            .forEach { copy ->
                calendar.deleteEvent(copy.id)
                rules.observeRules(NotificationTarget.EVENT, copy.id).first().forEach { rules.deleteRule(it.id) }
                notifier.cancel(copy.id)
            }
}
