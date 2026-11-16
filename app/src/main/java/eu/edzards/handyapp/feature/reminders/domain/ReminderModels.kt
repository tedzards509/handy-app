package eu.edzards.handyapp.feature.reminders.domain

import eu.edzards.handyapp.core.newId
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** FIXED_TIME repeats on a grid anchored at [Reminder.anchorAt]; COOLDOWN restarts the interval on completion. */
enum class ReminderType { FIXED_TIME, COOLDOWN }

/** [intervalUnit] is one of HOURS, DAYS, WEEKS, MONTHS. */
data class Reminder(
    val id: String = newId(),
    val title: String,
    val notes: String = "",
    val type: ReminderType,
    val intervalAmount: Int,
    val intervalUnit: ChronoUnit,
    val anchorAt: Instant,
    val nextDueAt: Instant = anchorAt,
    val lastCompletedAt: Instant? = null,
    val enabled: Boolean = true,
)

fun Reminder.completedAt(time: Instant, zone: ZoneId): Reminder =
    copy(lastCompletedAt = time, nextDueAt = nextDueAfterCompletion(time, zone))

fun Reminder.nextDueAfterCompletion(completedAt: Instant, zone: ZoneId): Instant = when (type) {
    ReminderType.COOLDOWN -> completedAt.atZone(zone).plus(intervalAmount.toLong(), intervalUnit).toInstant()
    ReminderType.FIXED_TIME -> {
        // Completing an occurrence (even early) moves past it; computed from the anchor so months don't drift.
        val threshold = maxOf(completedAt, nextDueAt)
        val anchor = anchorAt.atZone(zone)
        var step = 1L
        var due: ZonedDateTime
        do {
            due = anchor.plus(step++ * intervalAmount, intervalUnit)
        } while (!due.toInstant().isAfter(threshold))
        due.toInstant()
    }
}
