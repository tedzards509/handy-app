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
    private val ideas = listOf(idea("a", 1), idea("b", 3), idea("c", 6))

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
        assertEquals(6, idea("x", 5).accepted().motivation)
        assertEquals(10, idea("x", 10).accepted().motivation)
        assertEquals(4, idea("x", 5).rejected().motivation)
        assertEquals(1, idea("x", 1).rejected().motivation)
    }
}
