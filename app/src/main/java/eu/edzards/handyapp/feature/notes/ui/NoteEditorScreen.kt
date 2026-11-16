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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import eu.edzards.handyapp.core.ui.DragReorderColumn
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.core.ui.transparentTextFieldColors
import eu.edzards.handyapp.feature.notes.domain.ChecklistItem
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import eu.edzards.handyapp.feature.notes.domain.moved

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(noteId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = noteId) { handle -> NoteEditorViewModel(noteRepository, handle) }
    val state by vm.state.collectAsState()
    val haptics = rememberHaptics()
    var addMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    TextField(
                        value = state.title,
                        onValueChange = vm::setTitle,
                        placeholder = { Text(stringResource(R.string.untitled_note)) },
                        textStyle = MaterialTheme.typography.titleLarge,
                        singleLine = true,
                        colors = transparentTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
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

/** Text flows without chrome; list widgets keep a card. */
@Composable
private fun WidgetBody(widget: NoteWidget, onChange: (WidgetContent) -> Unit, onRemove: () -> Unit) {
    val haptics = rememberHaptics()
    val remove: @Composable () -> Unit = {
        IconButton(onClick = { haptics.reject(); onRemove() }) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (val content = widget.content) {
        is WidgetContent.Text -> Row(verticalAlignment = Alignment.Top) {
            TextField(
                value = content.text,
                onValueChange = { onChange(content.copy(text = it)) },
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
                ChecklistBody(content, onChange, Modifier.weight(1f))
                remove()
            }
        }
        is WidgetContent.Unknown -> Unit
    }
}

@Composable
private fun ChecklistBody(content: WidgetContent.Checklist, onChange: (WidgetContent) -> Unit, modifier: Modifier) {
    val haptics = rememberHaptics()
    fun update(items: List<ChecklistItem>) = onChange(content.copy(items = items))
    var focusId by remember { mutableStateOf<String?>(null) }
    fun add(items: List<ChecklistItem>, new: ChecklistItem) { focusId = new.id; update(items) }
    Column(modifier) {
        content.items.forEachIndexed { index, item ->
            val requester = remember { FocusRequester() }
            LaunchedEffect(focusId) { if (focusId == item.id) { requester.requestFocus(); focusId = null } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.checked,
                    onCheckedChange = {
                        haptics.toggle(it)
                        update(content.items.map { o -> if (o.id == item.id) o.copy(checked = it) else o })
                    },
                )
                TextField(
                    value = item.text,
                    onValueChange = { text -> update(content.items.map { o -> if (o.id == item.id) o.copy(text = text) else o }) },
                    placeholder = { Text(stringResource(R.string.item)) },
                    singleLine = true,
                    textStyle = TextStyle(textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None)
                        .merge(MaterialTheme.typography.bodyLarge),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = {
                        val new = ChecklistItem()
                        add(content.items.toMutableList().apply { add(index + 1, new) }, new)
                    }),
                    colors = transparentTextFieldColors(),
                    modifier = Modifier.weight(1f).focusRequester(requester),
                )
                RowMenu(
                    onMoveUp = { update(content.items.moved(index, -1)) },
                    onMoveDown = { update(content.items.moved(index, 1)) },
                    onRemove = { update(content.items.filterNot { it.id == item.id }) },
                )
            }
        }
        TextButton(onClick = { val new = ChecklistItem(); add(content.items + new, new) }) {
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
