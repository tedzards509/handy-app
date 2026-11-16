package eu.edzards.handyapp.feature.diary.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.AddFab
import eu.edzards.handyapp.core.ui.ChoiceChips
import eu.edzards.handyapp.core.ui.DragReorderColumn
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption
import eu.edzards.handyapp.feature.diary.domain.hasOptions

@StringRes
private fun DiaryFieldType.labelRes() = when (this) {
    DiaryFieldType.SCALE -> R.string.field_type_scale
    DiaryFieldType.MOOD -> R.string.field_type_mood
    DiaryFieldType.YES_NO -> R.string.field_type_yes_no
    DiaryFieldType.CHOICE -> R.string.field_type_choice
    DiaryFieldType.SINGLE_CHOICE -> R.string.field_type_single_choice
    DiaryFieldType.TEXT -> R.string.field_type_text
}

private val fieldTypes = listOf(DiaryFieldType.SCALE, DiaryFieldType.MOOD, DiaryFieldType.YES_NO, DiaryFieldType.SINGLE_CHOICE, DiaryFieldType.CHOICE, DiaryFieldType.TEXT)

/** [editing] false hides the dialog; a null-field [FieldDraft] means a new field. */
private data class FieldDraft(val field: DiaryField?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FieldEditorScreen(onBack: () -> Unit) {
    val vm = appViewModel { FieldEditorViewModel(diaryRepository) }
    val fields by vm.fields.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf<FieldDraft?>(null) }
    val haptics = rememberHaptics()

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
        floatingActionButton = { AddFab(stringResource(R.string.diary_add_field), { draft = FieldDraft(null) }) },
    ) { padding ->
        DragReorderColumn(
            fields,
            key = { it.id },
            onMove = vm::move,
            modifier = Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 88.dp),
        ) { field ->
            ListItem(
                headlineContent = { Text(field.label) },
                supportingContent = { Text(stringResource(field.type.labelRes())) },
                trailingContent = {
                    Row {
                        IconButton(onClick = { draft = FieldDraft(field) }) {
                            Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                        }
                        IconButton(onClick = { haptics.reject(); vm.archive(field) }) {
                            Icon(Icons.Filled.Archive, stringResource(R.string.archive))
                        }
                    }
                },
            )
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
    var newOptionId by remember { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()
    val valid = label.isNotBlank() && (!type.hasOptions() || options.any { it.label.isNotBlank() })

    EditorDialog(onDismiss = onDismiss, onSave = { onSave(label, type, options.toList()) }, saveEnabled = valid) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text(stringResource(R.string.diary_field_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        ChoiceChips(fieldTypes, type, { type = it }, { stringResource(it.labelRes()) })
        if (type.hasOptions()) {
            options.forEachIndexed { i, option ->
                val focus = remember { FocusRequester() }
                if (option.id == newOptionId) LaunchedEffect(option.id) { focus.requestFocus(); newOptionId = null }
                Row {
                    OutlinedTextField(
                        value = option.label,
                        onValueChange = { options[i] = option.copy(label = it) },
                        label = { Text(stringResource(R.string.diary_option_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).focusRequester(focus),
                    )
                    IconButton(onClick = { options.removeAt(i) }) {
                        Icon(Icons.Filled.Close, stringResource(R.string.diary_remove_option))
                    }
                }
            }
            TextButton(onClick = {
                haptics.tick()
                DiaryOption(label = "").also { options.add(it); newOptionId = it.id }
            }) { Text(stringResource(R.string.diary_add_option)) }
        }
    }
}
