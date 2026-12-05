package eu.edzards.handyapp.core.notification.domain

import eu.edzards.handyapp.feature.reminders.domain.Reminder

/** Schedules a reminder's notification from its REMINDER [NotificationRule]s, or at the due time without rules. */
interface ReminderNotifier {
    suspend fun schedule(reminder: Reminder)

    /** Completes the reminder, dismisses its notification and arms the next due time. */
    suspend fun complete(reminderId: String)

    fun cancelReminder(id: String)
}
