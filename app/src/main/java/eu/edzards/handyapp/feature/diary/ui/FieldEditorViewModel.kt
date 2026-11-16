package eu.edzards.handyapp.feature.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.diary.domain.applyFieldEdit
import eu.edzards.handyapp.feature.diary.domain.hasOptions
import eu.edzards.handyapp.feature.diary.domain.moveField
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FieldEditorViewModel(private val repository: DiaryRepository) : ViewModel() {
    val fields: StateFlow<List<DiaryField>> = repository.observeFields()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [existing] null creates a new field at the end. */
    fun save(existing: DiaryField?, label: String, type: DiaryFieldType, options: List<DiaryOption>) {
        val clean = if (type.hasOptions()) options.filter { it.label.isNotBlank() } else emptyList()
        viewModelScope.launch {
            val toSave = existing?.let { applyFieldEdit(it, label.trim(), type, clean) }
                ?: listOf(DiaryField(label = label.trim(), type = type, options = clean, position = (fields.value.maxOfOrNull { it.position } ?: -1) + 1))
            toSave.forEach { repository.saveField(it) }
        }
    }

    fun move(from: Int, to: Int) {
        viewModelScope.launch { moveField(fields.value, from, to).forEach { repository.saveField(it) } }
    }

    fun archive(field: DiaryField) {
        viewModelScope.launch { repository.archiveField(field.id) }
    }
}
