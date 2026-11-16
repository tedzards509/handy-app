package eu.edzards.handyapp.feature.reminders.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE deleted = 0 ORDER BY nextDueAt")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE deleted = 0 AND id = :id")
    suspend fun getReminder(id: String): ReminderEntity?

    @Upsert
    suspend fun upsertReminder(reminder: ReminderEntity)

    @Query("UPDATE reminders SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteReminder(id: String, now: Long)

    @Upsert
    suspend fun upsertCompletion(completion: ReminderCompletionEntity)

    @Query("SELECT completedAt FROM reminder_completions WHERE deleted = 0 AND reminderId = :reminderId ORDER BY completedAt DESC")
    fun observeCompletions(reminderId: String): Flow<List<Long>>
}
