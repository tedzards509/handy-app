package eu.edzards.handyapp.core.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DaysTest {
    @Test
    fun diaryDayRollsOverAtSixAm() {
        val day = LocalDate.of(2026, 11, 16)
        assertEquals(day.minusDays(1), diaryDateAt(day.atTime(5, 59)))
        assertEquals(day, diaryDateAt(day.atTime(6, 0)))
        assertEquals(day, diaryDateAt(LocalDateTime.of(2026, 11, 17, 2, 0)))
    }

    @Test
    fun weekStartIsMonday() {
        val monday = LocalDate.of(2026, 11, 16)
        assertEquals(monday, weekStartOf(monday))
        assertEquals(monday, weekStartOf(monday.plusDays(6)))
    }
}
