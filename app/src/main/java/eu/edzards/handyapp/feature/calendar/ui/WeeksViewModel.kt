package eu.edzards.handyapp.feature.calendar.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.time.weekStartOf
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.feature.calendar.domain.ApplyScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.WeekNote
import eu.edzards.handyapp.feature.calendar.domain.defaultLocalCalendarId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

private const val WEEKS_BACK = 26L
private const val WEEKS_AHEAD = 78L

/** Weeks around the current one with their template assignment and note; also lists and creates templates. */
class WeeksViewModel(
    private val schedules: ScheduleRepository,
    private val calendar: CalendarRepository,
    private val apply: ApplyScheduleTemplate,
    private val clock: Clock,
) : ViewModel() {
    val thisWeek: LocalDate = weekStartOf(LocalDate.now(clock))
    val weeks: List<LocalDate> = (-WEEKS_BACK..WEEKS_AHEAD).map { thisWeek.plusWeeks(it) }
    val thisWeekIndex = WEEKS_BACK.toInt()

    val templates: StateFlow<List<ScheduleTemplate>> = schedules.observeTemplates().stateInScope(emptyList())

    /** Assignments of deleted templates are left out. */
    val assignments: StateFlow<Map<LocalDate, String>> =
        combine(schedules.observeAssignments(weeks.first(), weeks.last()), templates) { list, existing ->
            val ids = existing.map { it.id }.toSet()
            list.filter { it.templateId in ids }.associate { it.weekStart to it.templateId }
        }.stateInScope(emptyMap())

    val notes: StateFlow<Map<LocalDate, String>> =
        schedules.observeWeekNotes(weeks.first(), weeks.last()).map { list -> list.associate { it.weekStart to it.text } }.stateInScope(emptyMap())

    /** Returns the new id at once, so the caller can open the template while it is saved. */
    fun createTemplate(name: String): String {
        val created = ScheduleTemplate(name = name)
        viewModelScope.launch { schedules.saveTemplate(created) }
        return created.id
    }

    /** Replaces the template copies in [weeks]; [defaultCalendarName] names the own calendar if none exists yet. */
    fun assign(templateId: String, weeks: Set<LocalDate>, defaultCalendarName: String) {
        viewModelScope.launch {
            apply.assign(templateId, weeks, calendar.defaultLocalCalendarId(defaultCalendarName, COLOR_PRESETS.first()), clock.zone)
        }
    }

    fun clear(weeks: Set<LocalDate>) {
        viewModelScope.launch { apply.clear(weeks, clock.zone) }
    }

    fun saveNote(week: LocalDate, text: String) {
        viewModelScope.launch { schedules.saveWeekNote(WeekNote(week, text)) }
    }

    private fun <T> Flow<T>.stateInScope(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
