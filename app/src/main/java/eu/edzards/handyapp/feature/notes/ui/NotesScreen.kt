package eu.edzards.handyapp.feature.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.AddFab
import eu.edzards.handyapp.core.ui.ScreenScaffold

@Composable
fun NotesScreen(
    onOpenDrawer: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenDiary: () -> Unit,
    onOpenActivities: () -> Unit,
) {
    val vm = appViewModel { NotesViewModel(noteRepository, clock) }
    val state by vm.state.collectAsState()
    var dialog by remember { mutableStateOf<NotesDialog?>(null) }
    var fabMenu by remember { mutableStateOf(false) }
    val atRoot = state.path.isEmpty()

    BackHandler(enabled = !atRoot) { vm.navigateUp() }

    ScreenScaffold(
        title = state.path.lastOrNull()?.name ?: stringResource(R.string.notes_root),
        onOpenDrawer = onOpenDrawer,
        floatingActionButton = {
            Box {
                AddFab(stringResource(R.string.add), { fabMenu = true })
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
            if (atRoot) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PinnedTile(stringResource(R.string.nav_diary), Icons.AutoMirrored.Outlined.MenuBook, onOpenDiary, Modifier.weight(1f))
                    PinnedTile(stringResource(R.string.nav_activities), Icons.Outlined.Lightbulb, onOpenActivities, Modifier.weight(1f))
                }
                HorizontalDivider(Modifier.padding(top = 16.dp))
            } else {
                Breadcrumb(state.path.map { it.name }, onNavigate = { vm.navigateTo(it) })
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.folders, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { folder ->
                    WithItemMenu(
                        onRename = { dialog = NotesDialog.RenameFolder(folder) },
                        onMove = {
                            vm.startPicker(folder.id)
                            dialog = NotesDialog.MoveFolder(folder)
                        },
                        onDelete = { dialog = NotesDialog.DeleteFolder(folder) },
                        modifier = Modifier.animateItem(),
                    ) { onLongClick ->
                        FolderRow(folder.name, onClick = { vm.openFolder(folder) }, onLongClick = onLongClick)
                    }
                }
                items(state.notes, key = { it.id }) { note ->
                    val preview by remember(note.id) { vm.preview(note.id) }.collectAsState(initial = "")
                    WithItemMenu(
                        onRename = { dialog = NotesDialog.RenameNote(note) },
                        onMove = {
                            vm.startPicker(null)
                            dialog = NotesDialog.MoveNote(note)
                        },
                        onDelete = { dialog = NotesDialog.DeleteNote(note) },
                        modifier = Modifier.animateItem(),
                    ) { onLongClick ->
                        NoteCard(
                            note.title.ifBlank { stringResource(R.string.untitled_note) },
                            preview,
                            onClick = { onOpenNote(note.id) },
                            onLongClick = onLongClick,
                        )
                    }
                }
            }
        }
    }

    NotesDialogHost(dialog, vm, onDismiss = { dialog = null })
}
