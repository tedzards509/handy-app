package eu.edzards.handyapp.feature.reminders.data

import androidx.room.withTransaction
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.newId
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import eu.edzards.handyapp.feature.reminders.domain.completedAt
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class ReminderRepositoryImpl(private val db: AppDatabase, private val clock: Clock) : ReminderRepository {
    private val dao = db.reminderDao()

    override fun observeReminders() = dao.observeReminders().map { list -> list.map { it.toDomain() } }

    override suspend fun getReminder(id: String) = dao.getReminder(id)?.toDomain()

    override suspend fun saveReminder(reminder: Reminder) = dao.upsertReminder(reminder.toEntity(clock.millis()))

    override suspend fun deleteReminder(id: String) = dao.deleteReminder(id, clock.millis())

    override suspend fun complete(id: String) {
        val now = clock.instant()
        db.withTransaction {
            val reminder = dao.getReminder(id)?.toDomain() ?: return@withTransaction
            dao.upsertReminder(reminder.completedAt(now, ZoneId.systemDefault()).toEntity(now.toEpochMilli()))
            dao.upsertCompletion(ReminderCompletionEntity(newId(), id, now.toEpochMilli(), now.toEpochMilli()))
        }
    }

    override fun observeCompletions(reminderId: String) =
        dao.observeCompletions(reminderId).map { list -> list.map(Instant::ofEpochMilli) }
}

private fun Reminder.toEntity(now: Long) = ReminderEntity(
    id = id,
    title = title,
    notes = notes,
    type = type,
    intervalAmount = intervalAmount,
    intervalUnit = intervalUnit,
    anchorAt = anchorAt.toEpochMilli(),
    nextDueAt = nextDueAt.toEpochMilli(),
    lastCompletedAt = lastCompletedAt?.toEpochMilli(),
    enabled = enabled,
    updatedAt = now,
)

private fun ReminderEntity.toDomain() = Reminder(
    id = id,
    title = title,
    notes = notes,
    type = type,
    intervalAmount = intervalAmount,
    intervalUnit = intervalUnit,
    anchorAt = Instant.ofEpochMilli(anchorAt),
    nextDueAt = Instant.ofEpochMilli(nextDueAt),
    lastCompletedAt = lastCompletedAt?.let(Instant::ofEpochMilli),
    enabled = enabled,
)
