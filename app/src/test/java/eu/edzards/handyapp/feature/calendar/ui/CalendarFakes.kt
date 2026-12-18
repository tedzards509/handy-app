package eu.edzards.handyapp.feature.calendar.ui

import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant

class FakeCalendarRepository : CalendarRepository {
    val events = MutableStateFlow(emptyMap<String, Event>())
    override fun observeCalendars() = flowOf(emptyList<Calendar>())
    override suspend fun saveCalendar(calendar: Calendar) = Unit
    override suspend fun refreshExternalCalendars() = Unit
    override fun observeCategories() = flowOf(emptyList<Category>())
    override suspend fun saveCategory(category: Category) = Unit
    override suspend fun deleteCategory(id: String) = Unit
    override fun observeEvents(from: Instant, to: Instant) = events.map { it.values.filter { e -> e.start < to && e.end > from } }
    override suspend fun notifiableEvents(from: Instant, to: Instant) = events.value.values.toList()
    override suspend fun getEvent(id: String) = events.value[id]
    override fun observeDeadlines() = events.map { it.values.filter { e -> e.kind == EventKind.DEADLINE } }
    override suspend fun templateCopies(from: Instant, to: Instant) =
        events.value.values.filter { it.templateItemId != null && it.start >= from && it.start < to }
    override suspend fun saveEvent(event: Event) {
        events.value += event.id to event
    }
    override suspend fun deleteEvent(id: String) {
        events.value -= id
    }
}

class FakeRules : NotificationRuleRepository {
    val rules = MutableStateFlow(emptyMap<String, NotificationRule>())
    override fun observeRules(target: NotificationTarget, targetId: String?) =
        rules.map { all -> all.values.filter { it.target == target && it.targetId == targetId } }
    override suspend fun saveRule(rule: NotificationRule) {
        rules.value += rule.id to rule
    }
    override suspend fun deleteRule(id: String) {
        rules.value -= id
    }
}

class FakeNotifier : EventNotifier {
    val scheduled = mutableListOf<String>()
    val cancelled = mutableListOf<String>()
    override suspend fun schedule(event: Event) {
        scheduled += event.id
    }
    override suspend fun cancel(eventId: String) {
        cancelled += eventId
    }
}
