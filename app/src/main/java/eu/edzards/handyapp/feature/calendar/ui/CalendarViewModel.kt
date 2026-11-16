package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Editor state; [reminders] are minutes before the start. */
data class EventDraft(
    val event: Event,
    val reminders: List<Int>,
    val isNew: Boolean,
    val readOnly: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class CalendarViewModel(
    private val repository: CalendarRepository,
    private val rules: NotificationRuleRepository,
    private val notifier: EventNotifier,
) : ViewModel() {
    val zone: ZoneId = ZoneId.systemDefault()

    var date by mutableStateOf(LocalDate.now(zone))

    /** Bumped by [jumpTo], so views scroll back to [date] even when it did not change. */
    var jumps by mutableIntStateOf(0)
        private set

    fun jumpTo(target: LocalDate) {
        date = target
        jumps++
    }

    var editor by mutableStateOf<EventDraft?>(null)
        private set

    val calendars: StateFlow<List<Calendar>> = repository.observeCalendars().stateInScope(emptyList())
    val categories: StateFlow<List<Category>> = repository.observeCategories().stateInScope(emptyList())

    private val range = MutableStateFlow<Pair<Instant, Instant>?>(null)
    val events: StateFlow<List<Event>> =
        range.filterNotNull().flatMapLatest { (from, to) -> repository.observeEvents(from, to) }.stateInScope(emptyList())

    val query = MutableStateFlow("")
    val searchResults: StateFlow<List<Event>> = query.debounce(200)
        .flatMapLatest { if (it.isBlank()) flowOf(emptyList()) else repository.searchEvents(it.trim()) }
        .stateInScope(emptyList())

    init {
        refreshExternalCalendars()
    }

    fun showRange(from: LocalDate, days: Int) {
        range.value = from.atStartOfDay(zone).toInstant() to from.plusDays(days.toLong()).atStartOfDay(zone).toInstant()
    }

    fun refreshExternalCalendars() {
        viewModelScope.launch { repository.refreshExternalCalendars() }
    }

    fun isEditable(event: Event) =
        calendars.value.firstOrNull { it.id == event.calendarId }?.source.let { it == null || it == CalendarSource.LOCAL }

    fun openNew(start: Instant, end: Instant, allDay: Boolean = false) {
        val local = calendars.value.filter { it.source == CalendarSource.LOCAL }
        val calendarId = (local.firstOrNull { it.visible } ?: local.firstOrNull())?.id.orEmpty()
        editor = EventDraft(Event(calendarId = calendarId, title = "", start = start, end = end, allDay = allDay), listOf(10), isNew = true, readOnly = false)
    }

    fun open(event: Event) {
        viewModelScope.launch {
            val editable = isEditable(event)
            val reminders = if (editable) currentRules(event.id).map { it.minutesBefore }.sorted() else emptyList()
            editor = EventDraft(event, reminders, isNew = false, readOnly = !editable)
        }
    }

    fun closeEditor() {
        editor = null
    }

    /** [defaultCalendarName] names the local calendar created when none exists yet. */
    fun save(draft: EventDraft, defaultCalendarName: String) {
        editor = null
        viewModelScope.launch {
            var event = draft.event
            if (event.calendarId.isEmpty()) {
                val calendar = Calendar(name = defaultCalendarName, color = COLOR_PRESETS.first())
                repository.saveCalendar(calendar)
                event = event.copy(calendarId = calendar.id)
            }
            repository.saveEvent(event)
            val existing = currentRules(event.id)
            existing.filter { it.minutesBefore !in draft.reminders }.forEach { rules.deleteRule(it.id) }
            val kept = existing.map { it.minutesBefore }.toSet()
            draft.reminders.distinct().filter { it !in kept }.forEach {
                rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = event.id, minutesBefore = it))
            }
            notifier.schedule(event)
        }
    }

    fun delete(eventId: String) {
        editor = null
        viewModelScope.launch {
            repository.deleteEvent(eventId)
            currentRules(eventId).forEach { rules.deleteRule(it.id) }
            notifier.cancel(eventId)
        }
    }

    fun retime(event: Event, start: Instant, end: Instant) {
        viewModelScope.launch {
            val moved = event.copy(start = start, end = end)
            repository.saveEvent(moved)
            notifier.schedule(moved)
        }
    }

    fun setVisible(calendar: Calendar, visible: Boolean) {
        viewModelScope.launch { repository.saveCalendar(calendar.copy(visible = visible)) }
    }

    fun saveCalendar(calendar: Calendar) {
        viewModelScope.launch { repository.saveCalendar(calendar) }
    }

    fun deleteCalendar(id: String) {
        viewModelScope.launch { repository.deleteCalendar(id) }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch { repository.saveCategory(category) }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch { repository.deleteCategory(id) }
    }

    private suspend fun currentRules(eventId: String) = rules.observeRules(NotificationTarget.EVENT, eventId).first()

    private fun <T> Flow<T>.stateInScope(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}

