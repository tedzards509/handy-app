package eu.edzards.handyapp.feature.activities.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import eu.edzards.handyapp.feature.activities.domain.accepted
import eu.edzards.handyapp.feature.activities.domain.openSlots
import eu.edzards.handyapp.feature.activities.domain.rejected
import eu.edzards.handyapp.feature.activities.domain.suggest
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import kotlin.random.Random

data class ListWithIdeas(val list: ActivityList, val ideas: List<ActivityIdea>)

@OptIn(ExperimentalCoroutinesApi::class)
class ActivitiesViewModel(
    private val repository: ActivityRepository,
    calendar: CalendarRepository,
) : ViewModel() {
    val lists = repository.observeLists()
        .flatMapLatest { lists ->
            if (lists.isEmpty()) flowOf(emptyList()) else combine(lists.map { l ->
                repository.observeIdeas(l.id).let { f -> combine(flowOf(l), f, ::ListWithIdeas) }
            }) { it.toList() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = calendar.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveList(list: ActivityList) = viewModelScope.launch { repository.saveList(list) }
    fun deleteList(id: String) = viewModelScope.launch { repository.deleteList(id) }
    fun saveIdea(idea: ActivityIdea) = viewModelScope.launch { repository.saveIdea(idea) }
    fun deleteIdea(id: String) = viewModelScope.launch { repository.deleteIdea(id) }
}

class ActivityListViewModel(
    listId: String,
    private val repository: ActivityRepository,
    calendar: CalendarRepository,
) : ViewModel() {
    val categories = calendar.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val list = repository.observeList(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val ideas = repository.observeIdeas(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveList(list: ActivityList) = viewModelScope.launch { repository.saveList(list) }
    fun deleteList(id: String) = viewModelScope.launch { repository.deleteList(id) }
    fun saveIdea(idea: ActivityIdea) = viewModelScope.launch { repository.saveIdea(idea) }
    fun deleteIdea(id: String) = viewModelScope.launch { repository.deleteIdea(id) }
}

data class FillSlotState(
    val slots: List<Event> = emptyList(),
    val slot: Event? = null,
    val suggestion: ActivityIdea? = null,
    val done: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FillSlotViewModel(
    private val listId: String,
    private val repository: ActivityRepository,
    private val calendar: CalendarRepository,
    private val clock: Clock,
    private val random: Random = Random.Default,
) : ViewModel() {
    private val chosen = MutableStateFlow<String?>(null)
    private val rejectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val accepted = MutableStateFlow(false)

    private val slots = repository.observeList(listId).flatMapLatest { list ->
        val category = list?.categoryId ?: return@flatMapLatest emptyFlow()
        val now = clock.instant()
        calendar.observeEvents(now, now.plus(Duration.ofDays(HORIZON_DAYS))).map { it.openSlots(category, now) }
    }

    private val suggestion = MutableStateFlow<ActivityIdea?>(null)

    val state = combine(slots, chosen, suggestion, accepted) { slots, id, suggestion, done ->
        FillSlotState(slots, slots.firstOrNull { it.id == id }, suggestion, done)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FillSlotState())

    fun chooseSlot(id: String) {
        chosen.value = id
        rejectedIds.value = emptySet()
        accepted.value = false
        viewModelScope.launch { suggestion.value = next() }
    }

    fun accept(slot: Event, idea: ActivityIdea) = viewModelScope.launch {
        repository.saveIdea(idea.accepted())
        calendar.saveEvent(
            Event(
                calendarId = slot.calendarId,
                title = idea.title,
                description = idea.description,
                start = slot.start,
                end = slot.end,
                categoryId = slot.categoryId,
                activityIdeaId = idea.id,
            ),
        )
        accepted.value = true
        suggestion.value = null
    }

    fun reject(idea: ActivityIdea) = viewModelScope.launch {
        repository.saveIdea(idea.rejected())
        rejectedIds.update { it + idea.id }
        suggestion.value = next()
    }

    private suspend fun next(): ActivityIdea? {
        val ideas = repository.observeIdeas(listId).first()
        return ideas.suggest(rejectedIds.value, random.nextDouble())
    }

    private companion object {
        const val HORIZON_DAYS = 14L
    }
}
