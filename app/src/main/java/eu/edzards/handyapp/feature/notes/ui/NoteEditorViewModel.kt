package eu.edzards.handyapp.feature.notes.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.feature.notes.domain.ChecklistItem
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import eu.edzards.handyapp.feature.notes.domain.moved
import eu.edzards.handyapp.feature.notes.domain.withDefault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class EditorState(
    val loaded: Boolean = false,
    val title: String = "",
    val widgets: List<NoteWidget> = emptyList(),
)

@OptIn(FlowPreview::class)
class NoteEditorViewModel(
    private val repository: NoteRepository,
    handle: SavedStateHandle,
    private val debounceMillis: Long = 400,
) : ViewModel() {
    private val noteId: String = checkNotNull(handle["noteId"])
    private var note: Note? = null
    private var saved = EditorState()
    private var deleted = false
    private val writes = Mutex()

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state

    init {
        viewModelScope.launch {
            note = repository.observeNote(noteId).first()
            val widgets = repository.observeWidgets(noteId).first().withDefault(noteId)
            saved = EditorState(true, note?.title.orEmpty(), widgets)
            _state.value = saved
            _state.drop(1).debounce(debounceMillis).collect { persist(it) }
        }
    }

    /** Serialized with [delete], so a save in flight cannot upsert the note back after deletion. */
    private suspend fun persist(state: EditorState) = writes.withLock {
        val current = note ?: return
        if (deleted || !state.loaded || state == saved) return
        if (state.title != saved.title) repository.saveNote(current.copy(title = state.title).also { note = it })
        if (state.widgets != saved.widgets) repository.saveWidgets(noteId, state.widgets)
        saved = state
    }

    override fun onCleared() {
        val pending = _state.value
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { persist(pending) }
    }

    fun delete() {
        deleted = true
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { writes.withLock { repository.deleteNote(noteId) } }
    }

    fun setTitle(title: String) = _state.update { it.copy(title = title) }

    fun addText() = addWidget(WidgetContent.Text())

    fun addChecklist() = addWidget(WidgetContent.Checklist(listOf(ChecklistItem())))

    private fun addWidget(content: WidgetContent) = updateWidgets { list ->
        // a lone empty default text widget is replaced by the first real widget added
        val base = if (list.singleOrNull()?.content == WidgetContent.Text()) emptyList() else list
        base + NoteWidget(noteId = noteId, position = base.size, content = content)
    }

    /** Applies [transform] to the widget's latest content, so quick successive edits all survive. */
    fun setContent(widgetId: String, transform: (WidgetContent) -> WidgetContent) =
        updateWidgets { list -> list.map { if (it.id == widgetId) it.copy(content = transform(it.content)) else it } }

    fun moveWidget(from: Int, to: Int) = updateWidgets { it.moved(from, to - from) }

    fun removeWidget(widgetId: String) = updateWidgets { list -> list.filter { it.id != widgetId } }

    private fun updateWidgets(transform: (List<NoteWidget>) -> List<NoteWidget>) = _state.update { state ->
        state.copy(widgets = transform(state.widgets).withDefault(noteId))
    }
}
