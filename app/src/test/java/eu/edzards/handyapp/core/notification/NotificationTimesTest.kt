package eu.edzards.handyapp.core.notification

import eu.edzards.handyapp.core.notification.domain.nextDailyFire
import eu.edzards.handyapp.core.notification.domain.nextFireTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class NotificationTimesTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val base = Instant.parse("2026-03-10T10:00:00Z")

    @Test fun picksEarliestFutureOffset() {
        val now = Instant.parse("2026-03-10T08:30:00Z")
        assertEquals(Instant.parse("2026-03-10T09:00:00Z"), nextFireTime(base, listOf(0, 60, 15, 120), now))
    }

    @Test fun skipsPastOffsets() {
        val now = Instant.parse("2026-03-10T09:30:00Z")
        assertEquals(Instant.parse("2026-03-10T09:45:00Z"), nextFireTime(base, listOf(60, 15), now))
    }

    @Test fun nullWhenAllPastOrExactlyNow() {
        assertNull(nextFireTime(base, listOf(0), base))
        assertNull(nextFireTime(base, emptyList(), base.minusSeconds(1)))
    }

    @Test fun dailyFireTodayOrTomorrow() {
        val morning = Instant.parse("2026-03-10T06:00:00Z") // 07:00 local
        assertEquals(Instant.parse("2026-03-10T20:30:00Z"), nextDailyFire(21 * 60 + 30, morning, zone))
        assertEquals(Instant.parse("2026-03-11T06:00:00Z"), nextDailyFire(7 * 60, morning, zone))
    }

    @Test fun dailyFireAcrossDstKeepsLocalTime() {
        val now = Instant.parse("2026-03-28T12:00:00Z") // DST starts 2026-03-29
        assertEquals(Instant.parse("2026-03-29T05:00:00Z"), nextDailyFire(7 * 60, now, zone))
    }
}
