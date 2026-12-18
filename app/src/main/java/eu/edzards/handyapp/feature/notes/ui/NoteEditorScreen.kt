package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.DragReorderColumn
import eu.edzards.handyapp.core.ui.SubScreenScaffold
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.core.ui.transparentTextFieldColors
import eu.edzards.handyapp.feature.notes.domain.ChecklistItem
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import eu.edzards.handyapp.feature.notes.domain.moved

@Composable
fun NoteEditorScreen(noteId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = noteId) { handle -> NoteEditorViewModel(noteRepository, handle) }
    val state by vm.state.collectAsState()
    val haptics = rememberHaptics()
    var addMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        ConfirmDialog(
            stringResource(R.string.delete_named, state.title.ifBlank { stringResource(R.string.untitled_note) }),
            onDismiss = { confirmDelete = false },
            onConfirm = { confirmDelete = false; vm.delete(); onBack() },
        )
    }

    SubScreenScaffold(
        title = {
            // Seeded once the note has loaded; local so fast typing never waits for the ViewModel round trip.
            var title by remember(state.loaded) { mutableStateOf(state.title) }
            TextField(
                value = title,
                onValueChange = { title = it; vm.setTitle(it) },
                placeholder = { Text(stringResource(R.string.untitled_note)) },
                textStyle = MaterialTheme.typography.titleLarge,
                singleLine = true,
                colors = transparentTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        onBack = onBack,
        actions = {
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
        },
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = {
                        haptics.confirm()
                        addMenu = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_widget)) },
                )
                DropdownMenu(addMenu, onDismissRequest = { addMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.widget_text)) },
                        onClick = { addMenu = false; vm.addText() },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.widget_shopping_list)) },
                        onClick = { addMenu = false; vm.addChecklist() },
                    )
                }
            }
        },
    ) { padding ->
        DragReorderColumn(
            items = state.widgets,
            key = { it.id },
            onMove = vm::moveWidget,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 8.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 96.dp),
        ) { widget ->
            WidgetBody(widget, onChange = { vm.setContent(widget.id, it) }, onRemove = { vm.removeWidget(widget.id) })
        }
    }
}

/**
 * Text flows without chrome; list widgets keep a card. [onChange] transforms the latest content, so edits never apply
 * to a stale snapshot; text fields keep local state so fast typing never waits for the ViewModel round trip.
 */
@Composable
private fun WidgetBody(widget: NoteWidget, onChange: ((WidgetContent) -> WidgetContent) -> Unit, onRemove: () -> Unit) {
    val haptics = rememberHaptics()
    val remove: @Composable () -> Unit = {
        IconButton(onClick = { haptics.reject(); onRemove() }) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (val content = widget.content) {
        is WidgetContent.Text -> Row(verticalAlignment = Alignment.Top) {
            var text by remember(widget.id) { mutableStateOf(content.text) }
            TextField(
                value = text,
                onValueChange = { new -> text = new; onChange { if (it is WidgetContent.Text) it.copy(text = new) else it } },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = transparentTextFieldColors(),
                modifier = Modifier.weight(1f),
            )
            remove()
        }
        is WidgetContent.Checklist -> Card(
            Modifier.padding(vertical = 6.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Row {
                ChecklistBody(content.items, { transform -> onChange { if (it is WidgetContent.Checklist) it.copy(items = transform(it.items)) else it } }, Modifier.weight(1f))
                remove()
            }
        }
        is WidgetContent.Unknown -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { remove() }
    }
}

@Composable
private fun ChecklistBody(items: List<ChecklistItem>, update: ((List<ChecklistItem>) -> List<ChecklistItem>) -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    var focusId by remember { mutableStateOf<String?>(null) }
    fun add(new: ChecklistItem, transform: (List<ChecklistItem>) -> List<ChecklistItem>) { focusId = new.id; update(transform) }
    Column(modifier) {
        items.forEach { item ->
            key(item.id) {
                fun List<ChecklistItem>.index() = indexOfFirst { it.id == item.id }
                fun List<ChecklistItem>.edit(change: (ChecklistItem) -> ChecklistItem) = map { if (it.id == item.id) change(it) else it }
                val requester = remember { FocusRequester() }
                var text by remember { mutableStateOf(item.text) }
                LaunchedEffect(focusId) { if (focusId == item.id) { requester.requestFocus(); focusId = null } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.checked,
                        onCheckedChange = { checked ->
                            haptics.toggle(checked)
                            update { list -> list.edit { it.copy(checked = checked) } }
                        },
                    )
                    TextField(
                        value = text,
                        onValueChange = { new -> text = new; update { list -> list.edit { it.copy(text = new) } } },
                        placeholder = { Text(stringResource(R.string.item)) },
                        singleLine = true,
                        textStyle = TextStyle(textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None)
                            .merge(MaterialTheme.typography.bodyLarge),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = {
                            val new = ChecklistItem()
                            add(new) { list -> list.toMutableList().apply { add(list.index() + 1, new) } }
                        }),
                        colors = transparentTextFieldColors(),
                        modifier = Modifier.weight(1f).focusRequester(requester),
                    )
                    RowMenu(
                        onMoveUp = { update { list -> list.moved(list.index(), -1) } },
                        onMoveDown = { update { list -> list.moved(list.index(), 1) } },
                        onRemove = { update { list -> list.filterNot { it.id == item.id } } },
                    )
                }
            }
        }
        TextButton(onClick = { val new = ChecklistItem(); add(new) { it + new } }) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.add_item), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RowMenu(onMoveUp: () -> Unit, onMoveDown: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            listOf(R.string.move_up to onMoveUp, R.string.move_down to onMoveDown, R.string.delete to { haptics.reject(); onRemove() })
                .forEach { (label, action) ->
                    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { open = false; action() })
                }
        }
    }
}
