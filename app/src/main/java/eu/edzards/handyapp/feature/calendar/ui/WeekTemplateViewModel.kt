package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.ScheduleItem
import eu.edzards.handyapp.feature.calendar.domain.ScheduleRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.retimed
import eu.edzards.handyapp.feature.calendar.domain.toEvent
import eu.edzards.handyapp.feature.calendar.domain.toScheduleItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Template items are drawn on this fixed Monday in UTC, so grid minutes are week minutes without DST shifts. */
val TEMPLATE_WEEK: LocalDate = LocalDate.of(2001, 1, 1)
val TEMPLATE_ZONE: ZoneId = ZoneOffset.UTC

/** The item as an event on [TEMPLATE_WEEK], so it is edited in the shared [EventEditor]. */
fun ScheduleItem.toDraft(isNew: Boolean) = EventDraft(
    event = toEvent(TEMPLATE_WEEK, TEMPLATE_ZONE, calendarId.orEmpty()).copy(id = id),
    reminders = notificationOffsets,
    isNew = isNew,
    readOnly = false,
)

/** Edits the items of one week template on a Monday to Sunday grid. */
class WeekTemplateViewModel(
    private val templateId: String,
    private val schedules: ScheduleRepository,
    private val calendar: CalendarRepository,
) : ViewModel() {
    val template: StateFlow<ScheduleTemplate?> =
        schedules.observeTemplates().map { list -> list.firstOrNull { it.id == templateId } }.stateInScope(null)
    val items: StateFlow<List<ScheduleItem>> = schedules.observeItems(templateId).stateInScope(emptyList())
    val calendars: StateFlow<List<Calendar>> = calendar.observeCalendars().stateInScope(emptyList())
    val categories: StateFlow<List<Category>> = calendar.observeCategories().stateInScope(emptyList())

    var editor by mutableStateOf<EventDraft?>(null)
        private set

    fun rename(name: String) {
        viewModelScope.launch { schedules.saveTemplate(ScheduleTemplate(templateId, name)) }
    }

    fun delete() {
        viewModelScope.launch { schedules.deleteTemplate(templateId) }
    }

    /** Minutes are counted from Monday 00:00. */
    fun openNew(startMinute: Int, endMinute: Int) {
        val blank = ScheduleItem(templateId = templateId, dayOfWeek = DayOfWeek.MONDAY, start = LocalTime.MIDNIGHT, end = LocalTime.MIDNIGHT)
        editor = blank.retimed(startMinute, endMinute).toDraft(isNew = true).copy(reminders = listOf(10))
    }

    fun open(itemId: String) {
        editor = items.value.firstOrNull { it.id == itemId }?.toDraft(isNew = false)
    }

    fun closeEditor() {
        editor = null
    }

    fun save(draft: EventDraft) {
        editor = null
        val item = draft.event.toScheduleItem(templateId, draft.reminders.distinct().sorted(), TEMPLATE_WEEK, TEMPLATE_ZONE)
        viewModelScope.launch { schedules.saveItem(item) }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch { calendar.saveCategory(category) }
    }

    fun deleteItem(id: String) {
        editor = null
        viewModelScope.launch { schedules.deleteItem(id) }
    }

    fun retime(itemId: String, startMinute: Int, endMinute: Int) {
        val item = items.value.firstOrNull { it.id == itemId } ?: return
        viewModelScope.launch { schedules.saveItem(item.retimed(startMinute, endMinute)) }
    }

    private fun <T> Flow<T>.stateInScope(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
