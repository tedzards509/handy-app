package eu.edzards.handyapp.feature.notes.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.preview
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowserState(
    val path: List<Folder> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val notes: List<Note> = emptyList(),
)

/** Move destination picker: lists subfolders of [parent] (null = root), excluding the folder being moved. */
data class PickerState(val parent: Folder? = null, val folders: List<Folder> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModel(private val repository: NoteRepository) : ViewModel() {
    private val path = MutableStateFlow<List<Folder>>(emptyList())

    val state: StateFlow<BrowserState> = path.flatMapLatest { path ->
        val id = path.lastOrNull()?.id
        combine(repository.observeFolders(id), repository.observeNotes(id)) { folders, notes ->
            BrowserState(path, folders.sortedBy { it.name.lowercase() }, notes.sortedByDescending { it.updatedAt })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BrowserState())

    fun openFolder(folder: Folder) = path.update { it + folder }

    /** Truncates the path to [depth] folders (0 = root). Returns false when nothing changed. */
    fun navigateTo(depth: Int): Boolean {
        if (depth < 0 || depth >= path.value.size) return false
        path.update { it.take(depth) }
        return true
    }

    fun navigateUp(): Boolean = navigateTo(path.value.size - 1)

    fun preview(noteId: String) = repository.observeWidgets(noteId).map { it.preview() }

    fun createNote(onCreated: (String) -> Unit) {
        val note = Note(folderId = path.value.lastOrNull()?.id)
        viewModelScope.launch {
            repository.saveNote(note)
            onCreated(note.id)
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.saveFolder(Folder(parentId = path.value.lastOrNull()?.id, name = name.trim())) }
    }

    fun renameFolder(folder: Folder, name: String) {
        if (name.isBlank()) return
        val renamed = folder.copy(name = name.trim())
        path.update { list -> list.map { if (it.id == folder.id) renamed else it } }
        viewModelScope.launch { repository.saveFolder(renamed) }
    }

    fun renameNote(note: Note, title: String) {
        viewModelScope.launch { repository.saveNote(note.copy(title = title.trim())) }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch { repository.deleteNote(note.id) }
    }

    fun deleteFolder(folder: Folder) {
        viewModelScope.launch { deleteTree(folder.id) }
    }

    private suspend fun deleteTree(folderId: String) {
        repository.observeFolders(folderId).first().forEach { deleteTree(it.id) }
        repository.observeNotes(folderId).first().forEach { repository.deleteNote(it.id) }
        repository.deleteFolder(folderId)
    }

    private val pickerPath = MutableStateFlow<List<Folder>>(emptyList())
    private val pickerExcluded = MutableStateFlow<String?>(null)

    val picker: StateFlow<PickerState> = pickerPath.flatMapLatest { path ->
        combine(repository.observeFolders(path.lastOrNull()?.id), pickerExcluded) { folders, excluded ->
            PickerState(path.lastOrNull(), folders.filter { it.id != excluded }.sortedBy { it.name.lowercase() })
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PickerState())

    /** Starts the move picker at the root; [excludedFolderId] hides the folder being moved and so its subtree. */
    fun startPicker(excludedFolderId: String?) {
        pickerExcluded.value = excludedFolderId
        pickerPath.value = emptyList()
    }

    fun pickerOpen(folder: Folder) = pickerPath.update { it + folder }

    fun pickerUp() = pickerPath.update { it.dropLast(1) }

    fun moveNote(note: Note) {
        viewModelScope.launch { repository.saveNote(note.copy(folderId = pickerPath.value.lastOrNull()?.id)) }
    }

    fun moveFolder(folder: Folder) {
        viewModelScope.launch { repository.saveFolder(folder.copy(parentId = pickerPath.value.lastOrNull()?.id)) }
    }
}
