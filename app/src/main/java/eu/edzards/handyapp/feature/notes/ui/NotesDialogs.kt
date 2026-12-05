package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.NameDialog
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note

internal sealed interface NotesDialog {
    data object CreateFolder : NotesDialog
    data class RenameFolder(val folder: Folder) : NotesDialog
    data class RenameNote(val note: Note) : NotesDialog
    data class MoveFolder(val folder: Folder) : NotesDialog
    data class MoveNote(val note: Note) : NotesDialog
    data class DeleteFolder(val folder: Folder) : NotesDialog
    data class DeleteNote(val note: Note) : NotesDialog
}

@Composable
internal fun NotesDialogHost(dialog: NotesDialog?, vm: NotesViewModel, onDismiss: () -> Unit) {
    when (dialog) {
        null -> Unit
        NotesDialog.CreateFolder -> NameDialog(
            stringResource(R.string.new_folder),
            label = stringResource(R.string.folder_name),
            confirmLabel = stringResource(R.string.create),
            onDismiss = onDismiss,
            onConfirm = { vm.createFolder(it); onDismiss() },
        )
        is NotesDialog.RenameFolder -> NameDialog(
            stringResource(R.string.rename),
            label = stringResource(R.string.folder_name),
            initial = dialog.folder.name,
            onDismiss = onDismiss,
            onConfirm = { vm.renameFolder(dialog.folder, it); onDismiss() },
        )
        is NotesDialog.RenameNote -> NameDialog(
            stringResource(R.string.rename),
            label = stringResource(R.string.note_title),
            initial = dialog.note.title,
            onDismiss = onDismiss,
            onConfirm = { vm.renameNote(dialog.note, it); onDismiss() },
        )
        is NotesDialog.DeleteFolder -> ConfirmDialog(
            stringResource(R.string.delete_named, dialog.folder.name),
            onDismiss = onDismiss,
            onConfirm = { vm.deleteFolder(dialog.folder); onDismiss() },
        )
        is NotesDialog.DeleteNote -> ConfirmDialog(
            stringResource(R.string.delete_named, dialog.note.title.ifBlank { stringResource(R.string.untitled_note) }),
            onDismiss = onDismiss,
            onConfirm = { vm.deleteNote(dialog.note); onDismiss() },
        )
        is NotesDialog.MoveFolder, is NotesDialog.MoveNote -> {
            val picker by vm.picker.collectAsState()
            MoveDialog(
                picker,
                onUp = vm::pickerUp,
                onOpen = vm::pickerOpen,
                onDismiss = onDismiss,
                onConfirm = {
                    if (dialog is NotesDialog.MoveFolder) vm.moveFolder(dialog.folder)
                    if (dialog is NotesDialog.MoveNote) vm.moveNote(dialog.note)
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun MoveDialog(
    picker: PickerState,
    onUp: () -> Unit,
    onOpen: (Folder) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (picker.parent != null) {
                    IconButton(onClick = onUp) {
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
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { onOpen(folder) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.move_here)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
