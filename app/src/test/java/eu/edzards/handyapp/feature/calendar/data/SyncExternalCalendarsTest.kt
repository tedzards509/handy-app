package eu.edzards.handyapp.feature.calendar.data

import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncExternalCalendarsTest {
    private fun offer(id: String, color: Int = 1) = Calendar(id, id, color, CalendarSource.SYSTEM, id)

    private fun row(id: String, color: Int = 1, visible: Boolean = true, deleted: Boolean = false) =
        CalendarEntity(id, id, color, CalendarSource.SYSTEM, id, visible, 0, deleted)

    @Test
    fun unchangedRowsAreNotSaved() {
        assertEquals(emptyList<Calendar>() to emptyList<String>(), syncExternalCalendars(listOf(row("a")), listOf(offer("a"))))
    }

    @Test
    fun userChoicesSurviveAndNewCalendarsAreShown() {
        val (save, _) = syncExternalCalendars(listOf(row("a", color = 7, visible = false)), listOf(offer("a"), offer("b")))
        assertEquals(listOf(offer("b")), save)
    }

    @Test
    fun returningCalendarIsRestoredWithItsSettings() {
        val (save, _) = syncExternalCalendars(listOf(row("a", color = 7, visible = false, deleted = true)), listOf(offer("a")))
        assertEquals(listOf(offer("a", color = 7).copy(visible = false)), save)
    }

    @Test
    fun vanishedCalendarsAreDeletedOnce() {
        val (_, delete) = syncExternalCalendars(listOf(row("a"), row("b", deleted = true)), emptyList())
        assertEquals(listOf("a"), delete)
    }
}
