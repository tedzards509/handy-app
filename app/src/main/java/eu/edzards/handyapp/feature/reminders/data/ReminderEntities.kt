package eu.edzards.handyapp.feature.reminders.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import java.time.temporal.ChronoUnit

/** Times are epoch millis. */
@Entity(tableName = "reminders", indices = [Index("nextDueAt")])
data class ReminderEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notes: String,
    val type: ReminderType,
    val intervalAmount: Int,
    val intervalUnit: ChronoUnit,
    val anchorAt: Long,
    val nextDueAt: Long,
    val lastCompletedAt: Long?,
    val enabled: Boolean,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "reminder_completions", indices = [Index("reminderId")])
data class ReminderCompletionEntity(
    @PrimaryKey val id: String,
    val reminderId: String,
    val completedAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)
