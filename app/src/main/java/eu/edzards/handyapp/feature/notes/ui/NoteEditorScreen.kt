package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.feature.notes.domain.ChecklistItem
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import eu.edzards.handyapp.feature.notes.domain.moved

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(noteId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = noteId) { handle -> NoteEditorViewModel(noteRepository, handle) }
    val state by vm.state.collectAsState()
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
                        colors = transparentFieldColors(),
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
                    onClick = { addMenu = true },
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
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.widgets, key = { it.id }) { widget ->
                WidgetCard(
                    widget,
                    onChange = { vm.setContent(widget.id, it) },
                    onMove = { vm.moveWidget(widget.id, it) },
                    onRemove = { vm.removeWidget(widget.id) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun WidgetCard(
    widget: NoteWidget,
    onChange: (WidgetContent) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Box {
            when (val content = widget.content) {
                is WidgetContent.Text -> TextField(
                    value = content.text,
                    onValueChange = { onChange(content.copy(text = it)) },
                    minLines = 3,
                    colors = transparentFieldColors(),
                    modifier = Modifier.fillMaxWidth().padding(end = 40.dp),
                )
                is WidgetContent.Checklist -> ChecklistBody(content, onChange, Modifier.padding(end = 40.dp))
                is WidgetContent.Unknown -> Unit
            }
            RowMenu(
                onMoveUp = { onMove(-1) },
                onMoveDown = { onMove(1) },
                onRemove = onRemove,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
    }
}

@Composable
private fun ChecklistBody(content: WidgetContent.Checklist, onChange: (WidgetContent) -> Unit, modifier: Modifier) {
    val haptic = LocalHapticFeedback.current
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
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                    colors = transparentFieldColors(),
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
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            listOf(R.string.move_up to onMoveUp, R.string.move_down to onMoveDown, R.string.delete to onRemove)
                .forEach { (label, action) ->
                    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { open = false; action() })
                }
        }
    }
}

@Composable
private fun transparentFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
)
