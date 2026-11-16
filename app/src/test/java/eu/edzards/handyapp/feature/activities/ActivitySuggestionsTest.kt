package eu.edzards.handyapp.feature.activities

import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.accepted
import eu.edzards.handyapp.feature.activities.domain.openSlots
import eu.edzards.handyapp.feature.activities.domain.rejected
import eu.edzards.handyapp.feature.activities.domain.suggest
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class ActivitySuggestionsTest {
    private fun idea(id: String, m: Int) = ActivityIdea(id = id, listId = "l", title = id, motivation = m)
    private val ideas = listOf(idea("a", 10), idea("b", 30), idea("c", 60))

    @Test fun weightedByMotivation() {
        assertEquals("a", ideas.suggest(emptySet(), 0.05)?.id)
        assertEquals("b", ideas.suggest(emptySet(), 0.2)?.id)
        assertEquals("c", ideas.suggest(emptySet(), 0.9)?.id)
    }

    @Test fun skipsExcludedAndEmpty() {
        assertEquals("c", ideas.suggest(setOf("a", "b"), 0.0)?.id)
        assertNull(ideas.suggest(ideas.map { it.id }.toSet(), 0.5))
        assertNull(emptyList<ActivityIdea>().suggest(emptySet(), 0.5))
    }

    @Test fun motivationClamped() {
        assertEquals(60, idea("x", 50).accepted().motivation)
        assertEquals(100, idea("x", 95).accepted().motivation)
        assertEquals(0, idea("x", 5).rejected().motivation)
    }

    @Test fun openSlotsExcludesFilledPastAndOtherCategories() {
        fun at(h: Long) = Instant.ofEpochSecond(h * 3600)
        fun ev(s: Long, e: Long, kind: EventKind, cat: String? = "c", idea: String? = null) =
            Event(calendarId = "cal", title = "t", start = at(s), end = at(e), kind = kind, categoryId = cat, activityIdeaId = idea)
        val open = ev(10, 12, EventKind.SLOT)
        val events = listOf(
            open,
            ev(14, 16, EventKind.SLOT),
            ev(14, 16, EventKind.EVENT, idea = "i"),
            ev(1, 2, EventKind.SLOT),
            ev(10, 12, EventKind.SLOT, cat = "other"),
        )
        assertEquals(listOf(open), events.openSlots("c", at(5)))
    }
}
