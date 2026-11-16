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
}
