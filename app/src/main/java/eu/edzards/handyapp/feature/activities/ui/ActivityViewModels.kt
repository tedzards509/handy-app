package eu.edzards.handyapp.feature.activities.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ListWithIdeas(val list: ActivityList, val ideas: List<ActivityIdea>)

class ActivitiesViewModel(
    private val repository: ActivityRepository,
    calendar: CalendarRepository,
) : ViewModel() {
    val lists = combine(repository.observeLists(), repository.observeAllIdeas()) { lists, ideas ->
        val byList = ideas.groupBy { it.listId }
        lists.map { ListWithIdeas(it, byList[it.id].orEmpty()) }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories = calendar.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveList(list: ActivityList) = viewModelScope.launch { repository.saveList(list) }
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
