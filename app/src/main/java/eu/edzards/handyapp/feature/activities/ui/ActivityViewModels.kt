package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.feature.activities.domain.ActivityDeadlines
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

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

/** Dialog state of an activity; [reminders] are minutes before its deadline day starts. */
data class IdeaDraft(val idea: ActivityIdea, val deadline: LocalDate?, val reminders: List<Int>)

class ActivityListViewModel(
    listId: String,
    private val repository: ActivityRepository,
    calendar: CalendarRepository,
    private val deadlines: ActivityDeadlines,
) : ViewModel() {
    val categories = calendar.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val list = repository.observeList(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val ideas = repository.observeIdeas(listId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deadlineDates = deadlines.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    var editing by mutableStateOf<IdeaDraft?>(null)
        private set

    fun edit(idea: ActivityIdea) = viewModelScope.launch {
        val date = deadlines.observe().first()[idea.id]
        editing = IdeaDraft(idea, date, if (date == null) DEFAULT_DEADLINE_REMINDERS else deadlines.reminders(idea.id))
    }

    fun closeEditor() {
        editing = null
    }

    fun saveList(list: ActivityList) = viewModelScope.launch { deadlines.saveList(list) }
    fun deleteList(id: String) = viewModelScope.launch { deadlines.deleteList(id) }
    fun saveIdea(idea: ActivityIdea) = viewModelScope.launch { repository.saveIdea(idea) }

    /** [calendarName] names the deadlines calendar when it is created. */
    fun save(draft: IdeaDraft, calendarName: String) {
        editing = null
        viewModelScope.launch { deadlines.saveIdea(draft.idea, draft.deadline, draft.reminders, calendarName, COLOR_PRESETS.first()) }
    }

    fun deleteIdea(id: String) {
        editing = null
        viewModelScope.launch { deadlines.deleteIdea(id) }
    }
}

/** A day before the deadline day starts. */
private val DEFAULT_DEADLINE_REMINDERS = listOf(24 * 60)
