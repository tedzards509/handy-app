package eu.edzards.handyapp.feature.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.time.diaryDateAt
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import eu.edzards.handyapp.feature.diary.domain.fieldsForEntry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class FieldState(val field: DiaryField, val value: DiaryValue?)

data class DiaryUiState(val date: LocalDate, val today: LocalDate, val fields: List<FieldState>)

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(private val repository: DiaryRepository, clock: Clock) : ViewModel() {
    // shortcut: today is fixed at creation, so a screen left open across 06:00 keeps yesterday until recreated.
    private val today = diaryDateAt(LocalDateTime.now(clock.withZone(ZoneId.systemDefault())))
    private val date = MutableStateFlow(today)
    private val textJobs = mutableMapOf<String, Job>()

    val state: StateFlow<DiaryUiState?> = date.flatMapLatest { d ->
        combine(repository.observeFields(includeArchived = true), repository.observeEntry(d)) { fields, entry ->
            val values = entry?.values.orEmpty().associateBy { it.fieldId }
            DiaryUiState(d, today, fieldsForEntry(fields, entry).map { FieldState(it, values[it.id]) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { repository.ensureEntry(today) }
    }

    fun goTo(target: LocalDate) = date.update { target.coerceAtMost(today) }

    fun shift(days: Long) = date.update { it.plusDays(days).coerceAtMost(today) }

    fun setNumber(fieldId: String, number: Int?) = save(DiaryValue(fieldId, number = number))

    fun setOptions(fieldId: String, optionIds: List<String>) = save(DiaryValue(fieldId, optionIds = optionIds))

    fun setText(fieldId: String, text: String) {
        val d = date.value
        textJobs[fieldId]?.cancel()
        textJobs[fieldId] = viewModelScope.launch {
            delay(TEXT_DEBOUNCE_MS)
            repository.saveValue(d, DiaryValue(fieldId, text = text))
        }
    }

    private fun save(value: DiaryValue) {
        val d = date.value
        viewModelScope.launch { repository.saveValue(d, value) }
    }

    private companion object {
        const val TEXT_DEBOUNCE_MS = 400L
    }
}
