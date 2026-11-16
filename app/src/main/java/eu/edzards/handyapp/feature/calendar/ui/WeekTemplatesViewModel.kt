package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.time.weekStartOf
import eu.edzards.handyapp.feature.calendar.domain.ApplyScheduleTemplate
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.ScheduleItem
import eu.edzards.handyapp.feature.calendar.domain.ScheduleRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.retimed
import eu.edzards.handyapp.feature.calendar.domain.toEvent
import eu.edzards.handyapp.feature.calendar.domain.toScheduleItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

private const val WEEKS_BACK = 4L
private const val WEEKS_AHEAD = 78L

/** The item as an event on [TEMPLATE_WEEK], so it is edited in the shared [EventEditor]. */
fun ScheduleItem.toDraft(isNew: Boolean) = EventDraft(
    event = toEvent(TEMPLATE_WEEK, TEMPLATE_ZONE, calendarId.orEmpty()).copy(id = id),
    reminders = notificationOffsets,
    isNew = isNew,
    readOnly = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class WeekTemplatesViewModel(
    private val schedules: ScheduleRepository,
    private val calendar: CalendarRepository,
    private val apply: ApplyScheduleTemplate,
) : ViewModel() {
    val zone: ZoneId = ZoneId.systemDefault()
    val thisWeek: LocalDate = weekStartOf(LocalDate.now(zone))
    val weeks: List<LocalDate> = (-WEEKS_BACK..WEEKS_AHEAD).map { thisWeek.plusWeeks(it) }
    val thisWeekIndex = WEEKS_BACK.toInt()

    private val selectedId = MutableStateFlow<String?>(null)
    val templates: StateFlow<List<ScheduleTemplate>> = schedules.observeTemplates().stateInScope(emptyList())
    val template: StateFlow<ScheduleTemplate?> =
        combine(templates, selectedId) { list, id -> list.firstOrNull { it.id == id } ?: list.firstOrNull() }.stateInScope(null)
    val items: StateFlow<List<ScheduleItem>> =
        template.flatMapLatest { it?.let { schedules.observeItems(it.id) } ?: flowOf(emptyList()) }.stateInScope(emptyList())
    val assignments: StateFlow<Map<LocalDate, String>> = schedules.observeAssignments(weeks.first(), weeks.last())
        .map { list -> list.associate { it.weekStart to it.templateId } }
        .stateInScope(emptyMap())
    val calendars: StateFlow<List<Calendar>> = calendar.observeCalendars().stateInScope(emptyList())
    val categories: StateFlow<List<Category>> = calendar.observeCategories().stateInScope(emptyList())

    var editor by mutableStateOf<EventDraft?>(null)
        private set

    fun select(id: String) {
        selectedId.value = id
    }

    fun createTemplate(name: String) {
        val created = ScheduleTemplate(name = name)
        selectedId.value = created.id
        viewModelScope.launch { schedules.saveTemplate(created) }
    }

    fun renameTemplate(name: String) {
        val current = template.value ?: return
        viewModelScope.launch { schedules.saveTemplate(current.copy(name = name)) }
    }

    fun deleteTemplate() {
        val current = template.value ?: return
        viewModelScope.launch { schedules.deleteTemplate(current.id) }
    }

    /** Minutes are counted from Monday 00:00. */
    fun openNew(startMinute: Int, endMinute: Int) {
        val templateId = template.value?.id ?: return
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
        val templateId = template.value?.id ?: return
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

    /** [defaultCalendarName] names the local calendar created when none exists yet. */
    fun assign(weeks: Set<LocalDate>, defaultCalendarName: String) {
        val templateId = template.value?.id ?: return
        viewModelScope.launch { apply.assign(templateId, weeks, defaultCalendarId(defaultCalendarName), zone) }
    }

    fun clear(weeks: Set<LocalDate>) {
        viewModelScope.launch { apply.clear(weeks, zone) }
    }

    private suspend fun defaultCalendarId(name: String): String {
        val local = calendar.observeCalendars().first().filter { it.source == CalendarSource.LOCAL }
        return (local.firstOrNull { it.visible } ?: local.firstOrNull())?.id
            ?: Calendar(name = name, color = COLOR_PRESETS.first()).also { calendar.saveCalendar(it) }.id
    }

    private fun <T> Flow<T>.stateInScope(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
