@file:OptIn(ExperimentalFoundationApi::class)

package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.SubScreenScaffold
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineSpan
import eu.edzards.handyapp.feature.notes.domain.markdown.InlineType
import eu.edzards.handyapp.feature.notes.domain.markdown.editLink
import eu.edzards.handyapp.feature.notes.domain.markdown.insertLink
import eu.edzards.handyapp.feature.notes.domain.markdown.noteHeading
import eu.edzards.handyapp.feature.notes.ui.editor.EditorController
import eu.edzards.handyapp.feature.notes.ui.editor.FormattingToolbar
import eu.edzards.handyapp.feature.notes.ui.editor.MarkdownEditor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun NoteEditorScreen(noteId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = noteId) { handle -> NoteEditorViewModel(noteRepository, handle) }
    val note by vm.note.collectAsState()
    val loaded = note
    if (loaded == null) {
        SubScreenScaffold(title = {}, onBack = onBack)
    } else {
        NoteEditor(loaded.state, loaded.startEditing, onBack, onDelete = { vm.delete(); onBack() })
    }
}

/** A link being inserted ([span] null) or edited; [askLabel] false when the selection becomes the text. */
private data class LinkDraft(val span: InlineSpan?, val label: String, val url: String, val askLabel: Boolean)

/** Reading state while the field is unfocused, editing state while focused; Done or back returns to reading. */
@Composable
internal fun NoteEditor(state: TextFieldState, startEditing: Boolean, onBack: () -> Unit, onDelete: () -> Unit) {
    val scope = rememberCoroutineScope()
    val controller = remember(state) { EditorController(state, scope) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var link by remember { mutableStateOf<LinkDraft?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { if (startEditing) focusRequester.requestFocus() }
    BackHandler(enabled = controller.editing) { focusManager.clearFocus() }

    fun showUndo(count: Int) {
        val after = state.text.toString()
        scope.launch {
            val hide = launch {
                snapshotFlow { state.text.toString() }.first { it != after }
                snackbar.currentSnackbarData?.dismiss()
            }
            val result = snackbar.showSnackbar(
                resources.getQuantityString(R.plurals.items_deleted, count, count),
                actionLabel = resources.getString(R.string.undo),
                duration = SnackbarDuration.Short,
            )
            hide.cancel()
            if (result == SnackbarResult.ActionPerformed && state.text.toString() == after) state.undoState.undo()
        }
    }

    SubScreenScaffold(
        title = {},
        onBack = onBack,
        actions = {
            if (controller.editing) {
                IconButton(onClick = { state.undoState.undo() }, enabled = state.undoState.canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo))
                }
                IconButton(onClick = { state.undoState.redo() }, enabled = state.undoState.canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.redo))
                }
                TextButton(onClick = { focusManager.clearFocus() }) { Text(stringResource(R.string.done)) }
            } else {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            MarkdownEditor(
                controller,
                focusRequester,
                onEditLink = { span ->
                    val text = state.text
                    val url = if (span.type == InlineType.Link) span.url.orEmpty() else text.substring(span.start, span.end)
                    link = LinkDraft(span, text.substring(span.contentStart, span.contentEnd), url, askLabel = true)
                },
                onItemsDeleted = ::showUndo,
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            )
            if (controller.editing) {
                HorizontalDivider()
                FormattingToolbar(
                    controller,
                    onLink = { link = LinkDraft(null, "", "", askLabel = controller.selection.collapsed) },
                    onItemsDeleted = ::showUndo,
                )
            }
        }
    }

    link?.let { draft ->
        var label by remember(draft) { mutableStateOf(draft.label) }
        var url by remember(draft) { mutableStateOf(draft.url) }
        EditorDialog(
            onDismiss = { link = null },
            onSave = {
                link = null
                val span = draft.span
                if (span == null) {
                    controller.apply(insertLink(state.text, controller.selection, label.trim(), url.trim()))
                } else {
                    controller.apply(editLink(span, label.trim(), url.trim()))
                }
            },
            title = stringResource(if (draft.span == null) R.string.add_link else R.string.edit_link),
            saveEnabled = url.isNotBlank(),
        ) {
            if (draft.askLabel) OutlinedTextField(label, { label = it }, label = { Text(stringResource(R.string.link_text)) }, singleLine = true)
            OutlinedTextField(url, { url = it }, label = { Text(stringResource(R.string.link_url)) }, singleLine = true)
        }
    }

    if (confirmDelete) {
        val title = noteHeading(state.text.toString()).title.ifBlank { stringResource(R.string.new_note) }
        ConfirmDialog(
            stringResource(R.string.delete_named, title),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; onDelete() },
        )
    }
}
