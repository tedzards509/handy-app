package eu.edzards.handyapp.feature.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.time.diaryDateAt
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import eu.edzards.handyapp.feature.diary.domain.fieldsForEntry
import eu.edzards.handyapp.feature.diary.domain.followToday
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
class DiaryViewModel(private val repository: DiaryRepository, private val clock: Clock) : ViewModel() {
    private fun currentDiaryDay() = diaryDateAt(LocalDateTime.now(clock.withZone(ZoneId.systemDefault())))

    private val today = MutableStateFlow(currentDiaryDay())
    private val date = MutableStateFlow(today.value)
    private val pendingText = mutableMapOf<Pair<LocalDate, String>, String>()
    private val textJobs = mutableMapOf<Pair<LocalDate, String>, Job>()

    val state: StateFlow<DiaryUiState?> = combine(date, today, ::Pair).flatMapLatest { (d, t) ->
        combine(repository.observeFields(includeArchived = true), repository.observeEntry(d)) { fields, entry ->
            val values = entry?.values.orEmpty().associateBy { it.fieldId }
            DiaryUiState(d, t, fieldsForEntry(fields, entry).map { FieldState(it, values[it.id]) })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            repository.ensureEntry(today.value)
            while (true) {
                delay(ROLLOVER_POLL_MS)
                val now = currentDiaryDay()
                val old = today.value
                if (now == old) continue
                date.update { followToday(it, old, now) }
                today.value = now
                repository.ensureEntry(now)
            }
        }
    }

    fun goTo(target: LocalDate) = date.update { target.coerceAtMost(today.value) }

    fun shift(days: Long) = date.update { it.plusDays(days).coerceAtMost(today.value) }

    fun setNumber(fieldId: String, number: Int?) = save(DiaryValue(fieldId, number = number))

    fun setOptions(fieldId: String, optionIds: List<String>) = save(DiaryValue(fieldId, optionIds = optionIds))

    fun setText(fieldId: String, text: String) {
        val key = date.value to fieldId
        pendingText[key] = text
        textJobs[key]?.cancel()
        textJobs[key] = viewModelScope.launch {
            delay(TEXT_DEBOUNCE_MS)
            saveText(key, text)
            pendingText.remove(key, text)
        }
    }

    override fun onCleared() {
        val pending = pendingText.toMap()
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { pending.forEach { (key, text) -> saveText(key, text) } }
    }

    private suspend fun saveText(key: Pair<LocalDate, String>, text: String) =
        repository.saveValue(key.first, DiaryValue(key.second, text = text))

    private fun save(value: DiaryValue) {
        val d = date.value
        viewModelScope.launch { repository.saveValue(d, value) }
    }

    private companion object {
        const val TEXT_DEBOUNCE_MS = 400L
        const val ROLLOVER_POLL_MS = 30_000L
    }
}
