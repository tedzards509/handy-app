package eu.edzards.handyapp.feature.calendar.ui

import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

private class FakeActivities(ideas: List<ActivityIdea>) : ActivityRepository {
    val ideas = ideas.associateBy { it.id }.toMutableMap()
    override fun observeLists() = flowOf(emptyList<ActivityList>())
    override fun observeList(id: String) = emptyFlow<ActivityList?>()
    override suspend fun saveList(list: ActivityList) = Unit
    override suspend fun deleteList(id: String) = Unit
    override fun observeIdeas(listId: String) = flowOf(ideas.values.toList())
    override fun observeAllIdeas() = flowOf(ideas.values.toList())
    override suspend fun ideasForCategory(categoryId: String) = if (categoryId == "c") ideas.values.toList() else emptyList()
    override suspend fun saveIdea(idea: ActivityIdea) { ideas[idea.id] = idea }
    override suspend fun deleteIdea(id: String) { ideas -= id }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SlotFillViewModelTest {
    private val repo = FakeActivities(listOf(ActivityIdea("a", "l", "A", motivation = 5), ActivityIdea("b", "l", "B", motivation = 5)))
    private val vm = SlotFillViewModel(repo, Random(1))

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun rejectingSkipsIdeasUntilNoneLeftAndLowersMotivation() {
        vm.start("c")
        val first = vm.round!!.suggestion!!
        vm.reject(first)
        val second = vm.round!!.suggestion!!
        assertEquals(setOf("a", "b"), setOf(first.id, second.id))
        vm.reject(second)
        assertNull(vm.round!!.suggestion)
        assertEquals(4, repo.ideas.getValue(first.id).motivation)
    }

    @Test fun acceptingRaisesMotivationAndEndsRound() {
        vm.start("c")
        val idea = vm.round!!.suggestion!!
        vm.accept(idea)
        assertNull(vm.round)
        assertEquals(6, repo.ideas.getValue(idea.id).motivation)
    }

    @Test fun categoryWithoutIdeasHasNoSuggestion() {
        vm.start("other")
        assertNull(vm.round!!.suggestion)
    }
}
