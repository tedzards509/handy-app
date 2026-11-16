package eu.edzards.handyapp.feature.reminders.domain

import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface ReminderRepository {
    fun observeReminders(): Flow<List<Reminder>>
    suspend fun getReminder(id: String): Reminder?
    suspend fun saveReminder(reminder: Reminder)
    suspend fun deleteReminder(id: String)

    /** Records a completion and advances nextDueAt. */
    suspend fun complete(id: String)
    fun observeCompletions(reminderId: String): Flow<List<Instant>>
}
