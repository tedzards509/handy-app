package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.notification.NotificationScheduler
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import eu.edzards.handyapp.feature.reminders.domain.dueAfterEdit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Reminder editor state; [date] is the initial due date of a new reminder, [offsets] are minutes before due. */
data class ReminderDraft(val existing: Reminder?, val date: LocalDate, val offsets: List<Int>)

class ReminderViewModel(
    private val repository: ReminderRepository,
    private val rules: NotificationRuleRepository,
    private val scheduler: NotificationScheduler,
    private val clock: Clock,
) : ViewModel() {
    /** Open reminders: completed one-shot reminders are hidden. */
    val reminders = repository.observeReminders().map { list -> list.filter { it.enabled } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var editor by mutableStateOf<ReminderDraft?>(null)
        private set

    fun openNew(date: LocalDate) {
        editor = ReminderDraft(null, date, emptyList())
    }

    fun open(reminder: Reminder) {
        viewModelScope.launch {
            editor = ReminderDraft(reminder, reminder.anchorAt.atZone(ZoneId.systemDefault()).toLocalDate(), offsets(reminder.id))
        }
    }

    fun closeEditor() {
        editor = null
    }

    /** [date] and [minuteOfDay] set the due time of ONCE and the first occurrence of FIXED_TIME. */
    fun save(
        existing: Reminder?,
        title: String,
        type: ReminderType,
        amount: Int,
        unit: ChronoUnit,
        date: LocalDate,
        minuteOfDay: Int,
        offsets: List<Int>,
    ) {
        editor = null
        viewModelScope.launch {
            val now = clock.instant()
            val zone = ZoneId.systemDefault()
            val anchor = when (type) {
                ReminderType.COOLDOWN -> existing?.anchorAt?.takeIf { existing.type == ReminderType.COOLDOWN } ?: now
                else -> date.atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(zone).toInstant()
            }
            val edited = (existing ?: Reminder(title = title, anchorAt = anchor))
                .copy(title = title, type = type, intervalAmount = amount, intervalUnit = unit, anchorAt = anchor, enabled = true)
            val reminder = edited.copy(nextDueAt = edited.dueAfterEdit(existing, now, zone))
            repository.saveReminder(reminder)
            val current = currentRules(reminder.id)
            current.filter { it.minutesBefore !in offsets }.forEach { rules.deleteRule(it.id) }
            val kept = current.map { it.minutesBefore }.toSet()
            offsets.distinct().filter { it !in kept }.forEach {
                rules.saveRule(NotificationRule(target = NotificationTarget.REMINDER, targetId = reminder.id, minutesBefore = it))
            }
            scheduler.schedule(reminder)
        }
    }

    private suspend fun offsets(id: String) = currentRules(id).map { it.minutesBefore }.sorted()

    private suspend fun currentRules(id: String) = rules.observeRules(NotificationTarget.REMINDER, id).first()

    fun complete(id: String) = viewModelScope.launch { scheduler.complete(id) }

    fun delete(id: String) {
        editor = null
        viewModelScope.launch {
            repository.deleteReminder(id)
            currentRules(id).forEach { rules.deleteRule(it.id) }
            scheduler.cancelReminder(id)
        }
    }
}
