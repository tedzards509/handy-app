package eu.edzards.handyapp.feature.activities

import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.accepted
import eu.edzards.handyapp.feature.activities.domain.rejected
import eu.edzards.handyapp.feature.activities.domain.suggest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
}
