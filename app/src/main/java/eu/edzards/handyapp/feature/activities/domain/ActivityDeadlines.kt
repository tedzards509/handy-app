package eu.edzards.handyapp.feature.activities.domain

import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.core.notification.domain.deleteRules
import eu.edzards.handyapp.core.notification.domain.setOffsets
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.deadlinesCalendarId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate

/** Fixed, so two synced devices write the same deadline event for an activity. */
fun deadlineEventId(activityId: String) = "deadline-$activityId"

/**
 * Activity edits that keep each activity's DEADLINE event in step: the event is the only store of the deadline date,
 * so edits made to it in the calendar show up in the activity.
 */
class ActivityDeadlines(
    private val activities: ActivityRepository,
    private val calendar: CalendarRepository,
    private val rules: NotificationRuleRepository,
    private val notifier: EventNotifier,
    private val clock: Clock,
) {
    /** Deadline dates by activity id. */
    fun observe(): Flow<Map<String, LocalDate>> = calendar.observeDeadlines().map { events ->
        events.mapNotNull { event -> event.activityIdeaId?.let { it to event.start.atZone(clock.zone).toLocalDate() } }.toMap()
    }

    /** Notification offsets of the activity's deadline in minutes before its day starts. */
    suspend fun reminders(activityId: String): List<Int> =
        rules.observeRules(NotificationTarget.EVENT, deadlineEventId(activityId)).first().map { it.minutesBefore }.sorted()

    /**
     * Saves [idea] and creates, moves or, for a null [date], deletes its deadline. [calendarName] and [calendarColor]
     * are used when the deadlines calendar does not exist yet.
     */
    suspend fun saveIdea(idea: ActivityIdea, date: LocalDate?, reminders: List<Int>, calendarName: String, calendarColor: Int) {
        activities.saveIdea(idea)
        val id = deadlineEventId(idea.id)
        if (date == null) return deleteDeadline(id)
        val start = date.atStartOfDay(clock.zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(clock.zone).toInstant()
        val base = calendar.getEvent(id)
            ?: Event(id = id, calendarId = calendar.deadlinesCalendarId(calendarName, calendarColor), title = "", start = start, end = end)
        val event = base.copy(
            title = idea.title,
            description = idea.ideas,
            start = start,
            end = end,
            allDay = true,
            kind = EventKind.DEADLINE,
            categoryId = activities.observeList(idea.listId).first()?.categoryId,
            activityIdeaId = idea.id,
        )
        calendar.saveEvent(event)
        rules.setOffsets(NotificationTarget.EVENT, id, reminders)
        notifier.schedule(event)
    }

    suspend fun deleteIdea(id: String) {
        activities.deleteIdea(id)
        deleteDeadline(deadlineEventId(id))
    }

    /** Saves [list] and moves its activities' deadlines into its category. */
    suspend fun saveList(list: ActivityList) {
        activities.saveList(list)
        val ids = activities.observeIdeas(list.id).first().map { it.id }.toSet()
        calendar.observeDeadlines().first()
            .filter { it.activityIdeaId in ids && it.categoryId != list.categoryId }
            .forEach { calendar.saveEvent(it.copy(categoryId = list.categoryId)) }
    }

    /** Deletes the list, its activities and their deadlines. */
    suspend fun deleteList(id: String) {
        val ideas = activities.observeIdeas(id).first()
        activities.deleteList(id)
        ideas.forEach { deleteDeadline(deadlineEventId(it.id)) }
    }

    private suspend fun deleteDeadline(eventId: String) {
        if (calendar.getEvent(eventId) == null) return
        calendar.deleteEvent(eventId)
        rules.deleteRules(NotificationTarget.EVENT, eventId)
        notifier.cancel(eventId)
    }
}
