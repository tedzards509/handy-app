package eu.edzards.handyapp.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.temporal.ChronoUnit

class NotificationOffsetsTest {
    @Test
    fun splitOffsetUsesLargestEvenUnit() {
        assertEquals(30 to ChronoUnit.HOURS, splitOffset(30 * 60))
        assertEquals(45 to ChronoUnit.MINUTES, splitOffset(45))
        assertEquals(2 to ChronoUnit.DAYS, splitOffset(2880))
        assertEquals(1 to ChronoUnit.WEEKS, splitOffset(10080))
        assertEquals(90 to ChronoUnit.MINUTES, splitOffset(90))
    }

    @Test
    fun unitMinutes() {
        assertEquals(listOf(1, 60, 1440, 10080), OFFSET_UNITS.map { it.minutes() })
    }
}
