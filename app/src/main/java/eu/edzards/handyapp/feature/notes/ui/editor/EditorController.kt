package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import eu.edzards.handyapp.feature.notes.domain.markdown.DisplayMap
import eu.edzards.handyapp.feature.notes.domain.markdown.EditResult
import eu.edzards.handyapp.feature.notes.domain.markdown.MarkdownCache
import eu.edzards.handyapp.feature.notes.domain.markdown.MarkdownLine
import eu.edzards.handyapp.feature.notes.domain.markdown.Selection
import eu.edzards.handyapp.feature.notes.domain.markdown.TextEdit
import eu.edzards.handyapp.feature.notes.domain.markdown.checklistAt
import eu.edzards.handyapp.feature.notes.domain.markdown.lineIndexAt
import eu.edzards.handyapp.feature.notes.domain.markdown.livePreview
import eu.edzards.handyapp.feature.notes.domain.markdown.mapOffset
import eu.edzards.handyapp.feature.notes.domain.markdown.renumber
import eu.edzards.handyapp.feature.notes.domain.markdown.sortChecklist
import eu.edzards.handyapp.feature.notes.domain.markdown.toggleTask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shared state of one note editor: the text, the parsed lines and live-preview map of the current text version
 * (each computed once), editing vs reading state, and checklist sorting after toggles.
 */
@Stable
class EditorController(
    val state: TextFieldState,
    private val scope: CoroutineScope,
    private val sinkChecked: Boolean = true,
    private val settleMillis: Long = 600,
) {
    private val cache = MarkdownCache()
    private var mapLines: List<MarkdownLine>? = null
    private var mapSelection: Selection? = null
    private var map = DisplayMap(emptyList())
    private val pendingSorts = HashMap<Int, Job>()

    /** True while the field is focused. */
    var editing by mutableStateOf(false)

    /** Reads the field's current layout; set once the field is first measured. */
    var layout: (() -> TextLayoutResult?)? by mutableStateOf(null)

    val lines: List<MarkdownLine> get() = cache.parse(state.text)

    val selection: Selection get() = state.selection.let { Selection(it.start, it.end) }

    fun parse(text: CharSequence) = cache.parse(text)

    /** The live-preview map for [text] with the cursor at [selection], null in the reading state. */
    fun displayMap(text: CharSequence, selection: Selection?): DisplayMap {
        val lines = cache.parse(text)
        if (lines !== mapLines || selection != mapSelection) {
            map = livePreview(lines, text, selection)
            mapLines = lines
            mapSelection = selection
        }
        return map
    }

    fun currentMap(): DisplayMap = displayMap(state.text, if (editing) selection else null)

    fun apply(result: EditResult?) {
        result ?: return
        state.edit {
            result.edits.asReversed().forEach { replace(it.start, it.end, it.text) }
            selection = TextRange(result.selection.start, result.selection.end)
            if (result.edits.isNotEmpty()) {
                val text = asCharSequence()
                val last = result.edits.last()
                val to = mapOffset(last.end, result.edits)
                renumber(cache.parse(text), text, result.edits.first().start, to).asReversed().forEach { replace(it.start, it.end, it.text) }
            }
        }
    }

    fun apply(edit: TextEdit) = state.edit { replace(edit.start, edit.end, edit.text) }

    /** Toggles the task on line [index] without touching focus or cursor; its checklist settles after a pause. */
    fun toggle(index: Int) {
        val lines = lines
        val key = checklistAt(lines, index)?.first()?.first?.let { lines[it].start } ?: return
        apply(toggleTask(lines, index))
        if (!sinkChecked) return
        pendingSorts.remove(key)?.cancel()
        pendingSorts[key] = scope.launch {
            delay(settleMillis)
            pendingSorts.remove(key)
            val now = this@EditorController.lines
            if (key <= state.text.length) apply(sortChecklist(now, state.text, now.lineIndexAt(key), selection))
        }
    }
}
