package eu.edzards.handyapp.feature.calendar.ui

import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Robolectric because the calendar UI formatters read the platform's locale patterns. */
@RunWith(AndroidJUnit4::class)
class AgendaDaysTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()
    private val today = LocalDate.parse("2026-11-16")

    @Test
    fun remindersJoinEventDaysAndOverdueOnesMoveToToday() {
        val event = Event(calendarId = "c", title = "e", start = at("2026-11-17T10:00"), end = at("2026-11-17T11:00"))
        val overdue = Reminder(title = "late", anchorAt = at("2026-11-10T09:00"))
        val later = Reminder(title = "later", anchorAt = at("2026-11-18T09:00"))
        val days = agendaDays(listOf(event), listOf(later, overdue), today, 7, today, zone)
        assertEquals(listOf("2026-11-16", "2026-11-17", "2026-11-18"), days.map { it.date.toString() })
        assertEquals(listOf(overdue), days[0].reminders)
        assertEquals(listOf(event), days[1].events)
        assertEquals(listOf(later), days[2].reminders)
    }

    @Test
    fun overdueRemindersAreHiddenWhenTodayIsNotShown() {
        val overdue = Reminder(title = "late", anchorAt = at("2026-11-10T09:00"))
        assertEquals(emptyList<AgendaDayItems>(), agendaDays(emptyList(), listOf(overdue), today.plusDays(1), 7, today, zone))
    }
}
