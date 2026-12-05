package eu.edzards.handyapp.feature.reminders.domain

import eu.edzards.handyapp.core.newId
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * ONCE is due at [Reminder.anchorAt] and is disabled when completed; FIXED_TIME repeats on a grid anchored at
 * [Reminder.anchorAt]; COOLDOWN restarts the interval on completion.
 */
enum class ReminderType { FIXED_TIME, COOLDOWN, ONCE }

/** [intervalUnit] is one of HOURS, DAYS, WEEKS, MONTHS; the interval is ignored for ONCE. */
data class Reminder(
    val id: String = newId(),
    val title: String,
    val notes: String = "",
    val type: ReminderType = ReminderType.ONCE,
    val intervalAmount: Int = 1,
    val intervalUnit: ChronoUnit = ChronoUnit.DAYS,
    val anchorAt: Instant,
    val nextDueAt: Instant = anchorAt,
    val lastCompletedAt: Instant? = null,
    val enabled: Boolean = true,
)

fun Reminder.completedAt(time: Instant, zone: ZoneId): Reminder =
    copy(lastCompletedAt = time, nextDueAt = nextDueAfterCompletion(time, zone), enabled = enabled && type != ReminderType.ONCE)

/** Due time after creating or editing; an edit that keeps the schedule of [previous] keeps its due time. */
fun Reminder.dueAfterEdit(previous: Reminder?, now: Instant, zone: ZoneId): Instant = when {
    previous != null && type == previous.type && anchorAt == previous.anchorAt &&
        intervalAmount == previous.intervalAmount && intervalUnit == previous.intervalUnit -> previous.nextDueAt
    type == ReminderType.ONCE -> anchorAt
    type == ReminderType.COOLDOWN -> nextDueAfterCompletion(lastCompletedAt ?: now, zone)
    anchorAt.isAfter(now) -> anchorAt
    else -> copy(nextDueAt = anchorAt).nextDueAfterCompletion(now, zone)
}

/** An [Reminder.intervalAmount] below 1 counts as 1. */
fun Reminder.nextDueAfterCompletion(completedAt: Instant, zone: ZoneId): Instant {
    val amount = intervalAmount.coerceAtLeast(1).toLong()
    return when (type) {
        ReminderType.ONCE -> nextDueAt
        ReminderType.COOLDOWN -> completedAt.atZone(zone).plus(amount, intervalUnit).toInstant()
        ReminderType.FIXED_TIME -> {
            // Completing an occurrence (even early) moves past it; computed from the anchor so months don't drift.
            val threshold = maxOf(completedAt, nextDueAt)
            val anchor = anchorAt.atZone(zone)
            var step = 1L
            var due: ZonedDateTime
            do {
                due = anchor.plus(step++ * amount, intervalUnit)
            } while (!due.toInstant().isAfter(threshold))
            due.toInstant()
        }
    }
}
