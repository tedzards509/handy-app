package eu.edzards.handyapp.feature.diary.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption

@StringRes
private fun DiaryFieldType.labelRes() = when (this) {
    DiaryFieldType.SCALE -> R.string.field_type_scale
    DiaryFieldType.MOOD -> R.string.field_type_mood
    DiaryFieldType.YES_NO -> R.string.field_type_yes_no
    DiaryFieldType.CHOICE -> R.string.field_type_choice
    DiaryFieldType.TEXT -> R.string.field_type_text
}

/** [editing] false hides the dialog; a null-field [FieldDraft] means a new field. */
private data class FieldDraft(val field: DiaryField?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldEditorScreen(onBack: () -> Unit) {
    val vm = appViewModel { FieldEditorViewModel(diaryRepository) }
    val fields by vm.fields.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf<FieldDraft?>(null) }
    val haptics = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.diary_fields_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { draft = FieldDraft(null) }) {
                Icon(Icons.Filled.Add, stringResource(R.string.diary_add_field))
            }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 88.dp)) {
            itemsIndexed(fields, key = { _, f -> f.id }) { i, field ->
                ListItem(
                    modifier = Modifier.animateItem(),
                    headlineContent = { Text(field.label) },
                    supportingContent = { Text(stringResource(field.type.labelRes())) },
                    trailingContent = {
                        Row {
                            IconButton(enabled = i > 0, onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.move(i, i - 1)
                            }) { Icon(Icons.Filled.KeyboardArrowUp, stringResource(R.string.move_up)) }
                            IconButton(enabled = i < fields.lastIndex, onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.move(i, i + 1)
                            }) { Icon(Icons.Filled.KeyboardArrowDown, stringResource(R.string.move_down)) }
                            IconButton(onClick = { draft = FieldDraft(field) }) {
                                Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                            }
                            IconButton(onClick = { vm.archive(field) }) {
                                Icon(Icons.Filled.Archive, stringResource(R.string.archive))
                            }
                        }
                    },
                )
            }
        }
    }

    draft?.let { d ->
        FieldDialog(
            existing = d.field,
            onDismiss = { draft = null },
            onSave = { label, type, options ->
                vm.save(d.field, label, type, options)
                draft = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FieldDialog(
    existing: DiaryField?,
    onDismiss: () -> Unit,
    onSave: (String, DiaryFieldType, List<DiaryOption>) -> Unit,
) {
    var label by remember { mutableStateOf(existing?.label.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type ?: DiaryFieldType.SCALE) }
    val options = remember { mutableStateListOf(*(existing?.options.orEmpty()).toTypedArray()) }
    val valid = label.isNotBlank() && (type != DiaryFieldType.CHOICE || options.any { it.label.isNotBlank() })

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = valid, onClick = { onSave(label, type, options.toList()) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        text = {
            Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.diary_field_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiaryFieldType.entries.forEach { t ->
                        FilterChip(
                            selected = t == type,
                            onClick = { type = t },
                            label = { Text(stringResource(t.labelRes())) },
                        )
                    }
                }
                if (type == DiaryFieldType.CHOICE) {
                    options.forEachIndexed { i, option ->
                        Row {
                            OutlinedTextField(
                                value = option.label,
                                onValueChange = { options[i] = option.copy(label = it) },
                                label = { Text(stringResource(R.string.diary_option_label)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { options.removeAt(i) }) {
                                Icon(Icons.Filled.Close, stringResource(R.string.diary_remove_option))
                            }
                        }
                    }
                    TextButton(onClick = { options.add(DiaryOption(label = "")) }) {
                        Text(stringResource(R.string.diary_add_option))
                    }
                }
            }
        },
    )
}
