package eu.edzards.handyapp.core.notification.domain

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Earliest `base - minutesBefore` that is still after [now], or null when all have passed. */
fun nextFireTime(base: Instant, minutesBefore: List<Int>, now: Instant): Instant? =
    minutesBefore.map { base.minus(it.toLong(), ChronoUnit.MINUTES) }.filter { it.isAfter(now) }.minOrNull()

/** Next local wall-clock occurrence of [minuteOfDay] strictly after [now]. */
fun nextDailyFire(minuteOfDay: Int, now: Instant, zone: ZoneId): Instant {
    val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
    val today = now.atZone(zone).toLocalDate()
    val candidate = today.atTime(time).atZone(zone).toInstant()
    return if (candidate.isAfter(now)) candidate else today.plusDays(1).atTime(time).atZone(zone).toInstant()
}
