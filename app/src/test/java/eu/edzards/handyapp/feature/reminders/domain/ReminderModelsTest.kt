package eu.edzards.handyapp.feature.reminders.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class ReminderModelsTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(zone).toInstant()

    private fun reminder(type: ReminderType, amount: Int, unit: ChronoUnit, anchor: String) =
        Reminder(title = "r", type = type, intervalAmount = amount, intervalUnit = unit, anchorAt = at(anchor))

    @Test
    fun cooldownRestartsFromCompletion() {
        val r = reminder(ReminderType.COOLDOWN, 3, ChronoUnit.DAYS, "2026-11-01T09:00")
        assertEquals(at("2026-11-08T18:30"), r.nextDueAfterCompletion(at("2026-11-05T18:30"), zone))
    }

    @Test
    fun fixedTimeEarlyCompletionSkipsToNextOccurrence() {
        val r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.DAYS, "2026-11-01T09:00")
        assertEquals(at("2026-11-02T09:00"), r.nextDueAfterCompletion(at("2026-11-01T07:00"), zone))
    }

    @Test
    fun fixedTimeLateCompletionSkipsMissedOccurrences() {
        val r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.WEEKS, "2026-11-02T09:00")
        assertEquals(at("2026-11-23T09:00"), r.nextDueAfterCompletion(at("2026-11-20T12:00"), zone))
    }

    @Test
    fun fixedTimeWithZeroIntervalStepsByOne() {
        val r = reminder(ReminderType.FIXED_TIME, 0, ChronoUnit.DAYS, "2026-11-01T09:00")
        assertEquals(at("2026-11-02T09:00"), r.nextDueAfterCompletion(at("2026-11-01T10:00"), zone))
    }

    @Test
    fun fixedTimeKeepsWallClockAcrossDst() {
        val r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.DAYS, "2026-10-24T09:00")
        assertEquals(at("2026-10-26T09:00"), r.nextDueAfterCompletion(at("2026-10-25T10:00"), zone))
    }

    @Test
    fun monthlyFromMonthEndDoesNotDrift() {
        var r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.MONTHS, "2027-01-31T09:00")
        r = r.completedAt(at("2027-01-31T10:00"), zone)
        assertEquals(at("2027-02-28T09:00"), r.nextDueAt)
        r = r.completedAt(at("2027-02-28T10:00"), zone)
        assertEquals(at("2027-03-31T09:00"), r.nextDueAt)
    }

    @Test
    fun onceIsDisabledAndKeepsItsDueTimeWhenCompleted() {
        val r = Reminder(title = "r", anchorAt = at("2026-11-20T09:00")).completedAt(at("2026-11-18T10:00"), zone)
        assertEquals(false, r.enabled)
        assertEquals(at("2026-11-20T09:00"), r.nextDueAt)
        assertEquals(at("2026-11-18T10:00"), r.lastCompletedAt)
    }

    @Test
    fun editKeepingTheScheduleKeepsTheDueTime() {
        val r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.DAYS, "2026-11-01T09:00").copy(nextDueAt = at("2026-11-17T09:00"))
        assertEquals(at("2026-11-17T09:00"), r.copy(title = "new").dueAfterEdit(r, at("2026-11-16T08:00"), zone))
    }

    @Test
    fun editChangingTheScheduleRestartsFromTheAnchor() {
        val r = reminder(ReminderType.FIXED_TIME, 1, ChronoUnit.MONTHS, "2026-11-01T09:00").copy(nextDueAt = at("2026-12-01T09:00"))
        val daily = r.copy(intervalUnit = ChronoUnit.DAYS)
        assertEquals(at("2026-11-17T09:00"), daily.dueAfterEdit(r, at("2026-11-16T12:00"), zone))
        val future = r.copy(anchorAt = at("2026-11-20T10:00"))
        assertEquals(at("2026-11-20T10:00"), future.dueAfterEdit(r, at("2026-11-16T12:00"), zone))
    }

    @Test
    fun newOnceIsDueAtItsAnchor() {
        val r = Reminder(title = "r", anchorAt = at("2026-11-10T09:00"))
        assertEquals(at("2026-11-10T09:00"), r.dueAfterEdit(null, at("2026-11-16T12:00"), zone))
    }
}
