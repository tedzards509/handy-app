package eu.edzards.handyapp.core.time

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** System clock whose zone follows the device setting; `Clock.systemDefaultZone()` keeps the zone it started with. */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
