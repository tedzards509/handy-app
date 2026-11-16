package eu.edzards.handyapp.feature.calendar.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class EventDisplayTest {
    private val t = Instant.ofEpochSecond(0)
    private fun ev(id: String, kind: EventKind = EventKind.EVENT, cat: String? = null, activity: String? = null) =
        Event(id = id, calendarId = "cal", title = "stored", start = t, end = t.plusSeconds(3600), kind = kind, categoryId = cat, activityTitle = activity)

    private val sport = Category(id = "sport", name = "Sport", color = 0)
    private val work = Category(id = "work", name = "Work", color = 0, visible = false)

    @Test fun slotShowsCategoryUntilFilledThenActivity() {
        val shown = listOf(ev("open", EventKind.SLOT, "sport"), ev("filled", EventKind.SLOT, "sport", "Climbing")).forDisplay(listOf(sport))
        assertEquals(listOf("Sport", "Climbing"), shown.map { it.title })
        assertFalse(shown[0].isFilledSlot)
        assertTrue(shown[1].isFilledSlot)
    }

    @Test fun hiddenCategoryDropsItsSlotsAndEvents() {
        val shown = listOf(ev("a", EventKind.SLOT, "work"), ev("b", cat = "work"), ev("c", cat = "sport"), ev("d")).forDisplay(listOf(sport, work))
        assertEquals(listOf("c", "d"), shown.map { it.id })
    }

    @Test fun eventsKeepTitleAndDeletedCategoryKeepsStoredSlotTitle() {
        val shown = listOf(ev("e", cat = "sport"), ev("s", EventKind.SLOT, "gone")).forDisplay(listOf(sport))
        assertEquals(listOf("stored", "stored"), shown.map { it.title })
    }
}
