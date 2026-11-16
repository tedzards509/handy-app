package eu.edzards.handyapp.feature.diary.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.AddFab
import eu.edzards.handyapp.core.ui.DragReorderColumn
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.diary.domain.DiaryField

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
                leadingContent = { Icon(field.type.icon(), contentDescription = null) },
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
