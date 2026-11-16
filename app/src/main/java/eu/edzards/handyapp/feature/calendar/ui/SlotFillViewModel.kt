package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import eu.edzards.handyapp.feature.activities.domain.accepted
import eu.edzards.handyapp.feature.activities.domain.rejected
import eu.edzards.handyapp.feature.activities.domain.suggest
import kotlinx.coroutines.launch
import kotlin.random.Random

/** One suggestion round for a category slot: rejected ideas are skipped until the next [start]. */
class SlotFillViewModel(
    private val activities: ActivityRepository,
    private val random: Random = Random.Default,
) : ViewModel() {
    /** Null before the round starts. */
    var round by mutableStateOf<FillRound?>(null)
        private set

    private var ideas = emptyList<ActivityIdea>()
    private val rejectedIds = mutableSetOf<String>()

    fun start(categoryId: String) {
        viewModelScope.launch {
            ideas = activities.ideasForCategory(categoryId)
            rejectedIds.clear()
            next()
        }
    }

    /** Raises the idea's motivation and ends the round; the caller writes the idea onto the slot. */
    fun accept(idea: ActivityIdea) {
        viewModelScope.launch { activities.saveIdea(idea.accepted()) }
        round = null
    }

    fun reject(idea: ActivityIdea) {
        viewModelScope.launch { activities.saveIdea(idea.rejected()) }
        rejectedIds += idea.id
        next()
    }

    fun cancel() {
        round = null
    }

    private fun next() {
        round = FillRound(ideas.suggest(rejectedIds, random.nextDouble()))
    }
}

/** [suggestion] is null once every idea of the category was rejected (or it has none). */
data class FillRound(val suggestion: ActivityIdea?)
