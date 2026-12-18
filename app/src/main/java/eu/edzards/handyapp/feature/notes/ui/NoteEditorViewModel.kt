package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [startEditing] is true for a note that was blank when opened (a new note). */
class LoadedNote(val state: TextFieldState, val startEditing: Boolean)

@OptIn(FlowPreview::class)
class NoteEditorViewModel(
    private val repository: NoteRepository,
    handle: SavedStateHandle,
    private val debounceMillis: Long = 400,
) : ViewModel() {
    private val noteId: String = checkNotNull(handle["noteId"])
    private var saved: String? = null
    private var deleted = false
    private val writes = Mutex()

    private val _note = MutableStateFlow<LoadedNote?>(null)
    val note: StateFlow<LoadedNote?> = _note

    init {
        viewModelScope.launch {
            val body = repository.observeNote(noteId).first()?.body ?: return@launch
            saved = body
            val state = TextFieldState(body)
            _note.value = LoadedNote(state, body.isBlank())
            snapshotFlow { state.text.toString() }.debounce(debounceMillis).collect { persist(it) }
        }
    }

    /** Serialized with [delete], so a save in flight cannot write after deletion. */
    private suspend fun persist(body: String) = writes.withLock {
        if (deleted || saved == null || body == saved) return
        repository.saveBody(noteId, body)
        saved = body
    }

    /** Final save in a scope that outlives the screen; a note left blank is deleted. */
    override fun onCleared() {
        val body = _note.value?.state?.text?.toString() ?: return
        if (body.isBlank()) delete() else CoroutineScope(Dispatchers.IO + NonCancellable).launch { persist(body) }
    }

    fun delete() {
        deleted = true
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { writes.withLock { repository.deleteNote(noteId) } }
    }
}
