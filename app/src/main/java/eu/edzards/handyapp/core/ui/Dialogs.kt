package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R

/**
 * Form dialog: destructive Delete on the left (only with [onDelete]), Cancel and the primary Save on the right.
 * Callers close the dialog themselves in [onSave]/[onDelete]. [content] scrolls, so it must not contain lazy lists.
 */
@Composable
fun EditorDialog(
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    saveEnabled: Boolean = true,
    saveLabel: String = stringResource(R.string.save),
    onDelete: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = title?.let { { Text(it) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
        },
        confirmButton = {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                if (onDelete != null) {
                    TextButton(
                        onClick = { haptics.reject(); onDelete() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.delete)) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(onClick = { haptics.confirm(); onSave() }, enabled = saveEnabled) { Text(saveLabel) }
            }
        },
    )
}

/** Yes/no question; [destructive] colors the confirm action as an error. Callers close it in [onConfirm]. */
@Composable
fun ConfirmDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = stringResource(R.string.delete),
    destructive: Boolean = true,
    text: String? = null,
) {
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = {
            TextButton(
                onClick = { if (destructive) haptics.reject() else haptics.confirm(); onConfirm() },
                colors = if (destructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Single text field dialog; the confirmed value is trimmed and never blank. */
@Composable
fun NameDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    initial: String = "",
    label: String = stringResource(R.string.name),
    confirmLabel: String = stringResource(R.string.save),
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onConfirm(name.trim()) },
        title = title,
        saveEnabled = name.isNotBlank(),
        saveLabel = confirmLabel,
    ) {
        OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true)
    }
}

/** Name and color dialog (calendars, categories); [showName] false edits only the color. The name is trimmed. */
@Composable
fun NameColorDialog(
    title: String,
    initialName: String,
    initialColor: Int,
    showName: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableIntStateOf(initialColor) }
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onConfirm(name.trim(), color) },
        title = title,
        saveEnabled = name.isNotBlank(),
    ) {
        if (showName) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
        }
        ColorPicker(color, { color = it })
    }
}
