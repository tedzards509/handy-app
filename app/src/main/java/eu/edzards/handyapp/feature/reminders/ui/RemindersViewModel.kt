package eu.edzards.handyapp.feature.reminders.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.notification.NotificationScheduler
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import eu.edzards.handyapp.feature.reminders.domain.nextDueAfterCompletion
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class RemindersViewModel(
    private val repository: ReminderRepository,
    private val rules: NotificationRuleRepository,
    private val scheduler: NotificationScheduler,
    private val clock: Clock,
) : ViewModel() {
    val reminders = repository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val diaryRule = rules.observeRules(NotificationTarget.DIARY, null)
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(existing: Reminder?, title: String, type: ReminderType, amount: Int, unit: ChronoUnit, minuteOfDay: Int, offsets: List<Int>) {
        viewModelScope.launch {
            val now = clock.instant()
            val zone = ZoneId.systemDefault()
            val anchor = when (type) {
                ReminderType.COOLDOWN -> existing?.anchorAt ?: now
                ReminderType.FIXED_TIME -> (existing?.anchorAt ?: now).atZone(zone).toLocalDate()
                    .atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(zone).toInstant()
            }
            val base = (existing ?: Reminder(title = title, type = type, intervalAmount = amount, intervalUnit = unit, anchorAt = anchor))
                .copy(title = title, type = type, intervalAmount = amount, intervalUnit = unit, anchorAt = anchor)
            val due = when (type) {
                ReminderType.COOLDOWN -> base.nextDueAfterCompletion(existing?.lastCompletedAt ?: now, zone)
                ReminderType.FIXED_TIME -> if (anchor.isAfter(now)) anchor else base.nextDueAfterCompletion(now, zone)
            }
            val reminder = base.copy(nextDueAt = due)
            repository.saveReminder(reminder)
            val existing = currentRules(reminder.id)
            existing.filter { it.minutesBefore !in offsets }.forEach { rules.deleteRule(it.id) }
            val kept = existing.map { it.minutesBefore }.toSet()
            offsets.distinct().filter { it !in kept }.forEach {
                rules.saveRule(NotificationRule(target = NotificationTarget.REMINDER, targetId = reminder.id, minutesBefore = it))
            }
            scheduler.schedule(reminder)
        }
    }

    suspend fun offsets(id: String) = currentRules(id).map { it.minutesBefore }.sorted()

    private suspend fun currentRules(id: String) = rules.observeRules(NotificationTarget.REMINDER, id).first()

    fun complete(id: String) = viewModelScope.launch { scheduler.complete(id) }

    fun delete(id: String) = viewModelScope.launch {
        repository.deleteReminder(id)
        currentRules(id).forEach { rules.deleteRule(it.id) }
        scheduler.cancelReminder(id)
    }

    fun saveDiary(enabled: Boolean, minuteOfDay: Int) = viewModelScope.launch { scheduler.saveDiary(enabled, minuteOfDay) }
}
