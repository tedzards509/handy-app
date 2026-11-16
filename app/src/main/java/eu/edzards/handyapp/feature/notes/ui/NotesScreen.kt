package eu.edzards.handyapp.feature.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note

private sealed interface NotesDialog {
    data object CreateFolder : NotesDialog
    data class RenameFolder(val folder: Folder) : NotesDialog
    data class RenameNote(val note: Note) : NotesDialog
    data class MoveFolder(val folder: Folder) : NotesDialog
    data class MoveNote(val note: Note) : NotesDialog
}

@Composable
fun NotesScreen(
    onOpenDrawer: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenDiary: () -> Unit,
    onOpenActivities: () -> Unit,
) {
    val vm = appViewModel { NotesViewModel(noteRepository) }
    val state by vm.state.collectAsState()
    val haptic = LocalHapticFeedback.current
    var dialog by remember { mutableStateOf<NotesDialog?>(null) }
    var fabMenu by remember { mutableStateOf(false) }
    val atRoot = state.path.isEmpty()

    BackHandler(enabled = !atRoot) { vm.navigateUp() }

    ScreenScaffold(
        title = state.path.lastOrNull()?.name ?: stringResource(R.string.notes_root),
        onOpenDrawer = onOpenDrawer,
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
                }
                DropdownMenu(fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.new_note)) },
                        onClick = {
                            fabMenu = false
                            vm.createNote(onOpenNote)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.new_folder)) },
                        onClick = {
                            fabMenu = false
                            dialog = NotesDialog.CreateFolder
                        },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (!atRoot) {
                Breadcrumb(state.path.map { it.name }, onNavigate = { vm.navigateTo(it) })
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (atRoot) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FolderRow(
                            stringResource(R.string.nav_diary),
                            Icons.AutoMirrored.Outlined.MenuBook,
                            onClick = onOpenDiary,
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FolderRow(stringResource(R.string.nav_activities), Icons.Outlined.Lightbulb, onClick = onOpenActivities)
                    }
                }
                items(state.folders, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { folder ->
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.animateItem()) {
                        FolderRow(
                            folder.name,
                            Icons.Outlined.Folder,
                            onClick = { vm.openFolder(folder) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menu = true
                            },
                        )
                        ItemMenu(
                            menu,
                            onDismiss = { menu = false },
                            onRename = { dialog = NotesDialog.RenameFolder(folder) },
                            onMove = {
                                vm.startPicker(folder.id)
                                dialog = NotesDialog.MoveFolder(folder)
                            },
                            onDelete = { vm.deleteFolder(folder) },
                        )
                    }
                }
                items(state.notes, key = { it.id }) { note ->
                    var menu by remember { mutableStateOf(false) }
                    val preview by remember(note.id) { vm.preview(note.id) }.collectAsState(initial = "")
                    Box(Modifier.animateItem()) {
                        NoteCard(
                            note.title.ifBlank { stringResource(R.string.untitled_note) },
                            preview,
                            onClick = { onOpenNote(note.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menu = true
                            },
                        )
                        ItemMenu(
                            menu,
                            onDismiss = { menu = false },
                            onRename = { dialog = NotesDialog.RenameNote(note) },
                            onMove = {
                                vm.startPicker(null)
                                dialog = NotesDialog.MoveNote(note)
                            },
                            onDelete = { vm.deleteNote(note) },
                        )
                    }
                }
            }
        }
    }

    when (val current = dialog) {
        null -> Unit
        NotesDialog.CreateFolder -> NameDialog(
            stringResource(R.string.new_folder), stringResource(R.string.folder_name), "", stringResource(R.string.create),
            onDismiss = { dialog = null },
            onConfirm = { vm.createFolder(it); dialog = null },
        )
        is NotesDialog.RenameFolder -> NameDialog(
            stringResource(R.string.rename), stringResource(R.string.folder_name), current.folder.name, stringResource(R.string.save),
            onDismiss = { dialog = null },
            onConfirm = { vm.renameFolder(current.folder, it); dialog = null },
        )
        is NotesDialog.RenameNote -> NameDialog(
            stringResource(R.string.rename), stringResource(R.string.note_title), current.note.title, stringResource(R.string.save),
            onDismiss = { dialog = null },
            onConfirm = { vm.renameNote(current.note, it); dialog = null },
        )
        is NotesDialog.MoveFolder -> MoveDialog(
            vm,
            onDismiss = { dialog = null },
            onConfirm = { vm.moveFolder(current.folder); dialog = null },
        )
        is NotesDialog.MoveNote -> MoveDialog(
            vm,
            onDismiss = { dialog = null },
            onConfirm = { vm.moveNote(current.note); dialog = null },
        )
    }
}

@Composable
private fun Breadcrumb(names: List<String>, onNavigate: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .animateContentSize()
            .padding(horizontal = 8.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        val all = listOf(stringResource(R.string.notes_root)) + names
        all.forEachIndexed { index, name ->
            if (index > 0) Icon(Icons.Outlined.ChevronRight, contentDescription = null)
            TextButton(onClick = { onNavigate(index) }, enabled = index < all.lastIndex) { Text(name, maxLines = 1) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderRow(
    name: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteCard(title: String, preview: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (preview.isNotEmpty()) {
                Text(
                    preview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ItemMenu(expanded: Boolean, onDismiss: () -> Unit, onRename: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit) {
    DropdownMenu(expanded, onDismissRequest = onDismiss) {
        listOf(
            R.string.rename to onRename,
            R.string.move to onMove,
            R.string.delete to onDelete,
        ).forEach { (label, action) ->
            DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = { onDismiss(); action() })
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MoveDialog(vm: NotesViewModel, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val picker by vm.picker.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (picker.parent != null) {
                    IconButton(onClick = vm::pickerUp) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
                Text(picker.parent?.name ?: stringResource(R.string.notes_root), maxLines = 1)
            }
        },
        text = {
            LazyColumn {
                items(picker.folders, key = { it.id }) { folder ->
                    ListItem(
                        headlineContent = { Text(folder.name) },
                        leadingContent = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                        modifier = Modifier.clickable { vm.pickerOpen(folder) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.move_here)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
