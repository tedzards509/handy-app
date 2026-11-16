package eu.edzards.handyapp.feature.diary.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.DragReorderColumn
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.SingleChoiceButtonGroup
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.core.ui.transparentTextFieldColors
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import eu.edzards.handyapp.feature.diary.domain.hasOptions

@StringRes
fun DiaryFieldType.labelRes() = when (this) {
    DiaryFieldType.SCALE -> R.string.field_type_scale
    DiaryFieldType.MOOD -> R.string.field_type_mood
    DiaryFieldType.YES_NO -> R.string.field_type_yes_no
    DiaryFieldType.CHOICE -> R.string.field_type_choice
    DiaryFieldType.SINGLE_CHOICE -> R.string.field_type_single_choice
    DiaryFieldType.TEXT -> R.string.field_type_text
}

@StringRes
private fun DiaryFieldType.shortLabelRes() = when (this) {
    DiaryFieldType.SCALE -> R.string.field_type_scale_short
    DiaryFieldType.CHOICE -> R.string.field_type_multiple_short
    DiaryFieldType.SINGLE_CHOICE -> R.string.field_type_single_short
    else -> labelRes()
}

fun DiaryFieldType.icon(): ImageVector = when (this) {
    DiaryFieldType.SCALE -> Icons.Outlined.LinearScale
    DiaryFieldType.MOOD -> Icons.Outlined.Mood
    DiaryFieldType.YES_NO -> Icons.Outlined.ToggleOn
    DiaryFieldType.CHOICE -> Icons.Outlined.CheckBox
    DiaryFieldType.SINGLE_CHOICE -> Icons.Outlined.RadioButtonChecked
    DiaryFieldType.TEXT -> Icons.AutoMirrored.Outlined.Notes
}

// Two connected rows of three: values, then choices and text.
private val typeRows = listOf(
    listOf(DiaryFieldType.SCALE, DiaryFieldType.MOOD, DiaryFieldType.YES_NO),
    listOf(DiaryFieldType.SINGLE_CHOICE, DiaryFieldType.CHOICE, DiaryFieldType.TEXT),
)

/** New ([existing] null) or edited diary field; unsubmitted text in the add row counts as an option on save. */
@Composable
internal fun FieldDialog(
    existing: DiaryField?,
    onDismiss: () -> Unit,
    onSave: (String, DiaryFieldType, List<DiaryOption>) -> Unit,
) {
    var label by remember { mutableStateOf(existing?.label.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: DiaryFieldType.SCALE) }
    val options = remember { mutableStateListOf(*(existing?.options.orEmpty()).toTypedArray()) }
    var pending by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<Int?>(null) }
    val haptics = rememberHaptics()
    val finalOptions = { if (pending.isBlank()) options.toList() else options + DiaryOption(label = pending.trim()) }
    val valid = label.isNotBlank() && (!type.hasOptions() || finalOptions().any { it.label.isNotBlank() })

    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onSave(label, type, finalOptions()) },
        title = stringResource(if (existing == null) R.string.diary_new_field else R.string.diary_edit_field),
        saveEnabled = valid,
    ) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text(stringResource(R.string.diary_field_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            typeRows.forEach { row ->
                SingleChoiceButtonGroup(row, type, { type = it; preview = null }, { stringResource(it.shortLabelRes()) })
            }
        }
        when {
            type.hasOptions() -> OptionList(
                options = options,
                single = type == DiaryFieldType.SINGLE_CHOICE,
                pending = pending,
                onPending = { pending = it },
                onAdd = {
                    if (pending.isNotBlank()) {
                        haptics.tick()
                        options.add(DiaryOption(label = pending.trim()))
                    }
                    pending = ""
                },
                onRemove = { haptics.reject(); options.remove(it) },
            )
            type != DiaryFieldType.TEXT -> Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    FieldControl(DiaryField(label = label, type = type), preview?.let { DiaryValue("", number = it) }, "", { preview = it }, {}, {})
                }
            }
        }
    }
}

@Composable
private fun OptionList(
    options: MutableList<DiaryOption>,
    single: Boolean,
    pending: String,
    onPending: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (DiaryOption) -> Unit,
) {
    val marker = if (single) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.CheckBoxOutlineBlank
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = MaterialTheme.shapes.large) {
        Column {
            DragReorderColumn(options, key = { it.id }, onMove = { from, to -> options.add(to, options.removeAt(from)) }) { option ->
                TextField(
                    value = option.label,
                    onValueChange = { new -> options.indexOfFirst { it.id == option.id }.takeIf { it >= 0 }?.let { options[it] = option.copy(label = new) } },
                    placeholder = { Text(stringResource(R.string.diary_option_label)) },
                    leadingIcon = { Icon(marker, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { onRemove(option) }) {
                            Icon(Icons.Outlined.Close, stringResource(R.string.diary_remove_option))
                        }
                    },
                    singleLine = true,
                    colors = transparentTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextField(
                value = pending,
                onValueChange = onPending,
                placeholder = { Text(stringResource(R.string.diary_add_option)) },
                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                colors = transparentTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
