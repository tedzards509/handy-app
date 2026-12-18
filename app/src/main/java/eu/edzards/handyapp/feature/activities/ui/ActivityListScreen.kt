package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.SubScreenScaffold
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.core.ui.rememberSkeletonFormatter
import eu.edzards.handyapp.feature.activities.domain.ActivityDeadlines
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea

@Composable
fun ActivityListScreen(listId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = listId) {
        ActivityListViewModel(
            listId, activityRepository, calendarRepository,
            ActivityDeadlines(activityRepository, calendarRepository, notificationRuleRepository, eventNotifier, clock),
        )
    }
    val categories by vm.categories.collectAsStateWithLifecycle()
    val list by vm.list.collectAsStateWithLifecycle()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    val deadlines by vm.deadlineDates.collectAsStateWithLifecycle()
    val dateFormatter = rememberSkeletonFormatter("MMMd")
    val calendarName = stringResource(R.string.calendar_deadlines)
    var editingList by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var quick by remember { mutableStateOf("") }
    val current = list
    val haptics = rememberHaptics()
    val addQuick = {
        if (quick.isNotBlank()) vm.saveIdea(ActivityIdea(listId = listId, title = quick.trim()))
        quick = ""
    }

    SubScreenScaffold(
        title = { Text(current?.name.orEmpty()) },
        onBack = onBack,
        actions = {
            IconButton({ editingList = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.edit)) }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            OutlinedTextField(
                value = quick,
                onValueChange = { quick = it },
                label = { Text(stringResource(R.string.quick_add_idea)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addQuick() }),
                trailingIcon = {
                    IconButton({ haptics.confirm(); addQuick() }, enabled = quick.isNotBlank()) {
                        Icon(Icons.Outlined.Add, stringResource(R.string.add_idea))
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            LazyColumn {
                items(ideas, key = { it.id }) { idea ->
                    ListItem(
                        overlineContent = deadlines[idea.id]?.let { { Text(it.format(dateFormatter)) } },
                        headlineContent = { Text(idea.title) },
                        supportingContent = idea.ideas.takeIf { it.isNotBlank() }?.let { { Text(it, maxLines = 2) } },
                        trailingContent = {
                            val label = stringResource(R.string.idea_motivation, idea.motivation)
                            Text(idea.motivation.toString(), Modifier.semantics { contentDescription = label })
                        },
                        modifier = Modifier.clickable { vm.edit(idea) },
                    )
                }
            }
        }
    }

    vm.editing?.let { draft ->
        IdeaDialog(
            draft, onDismiss = vm::closeEditor,
            onSave = { vm.save(it, calendarName) },
            onDelete = { vm.deleteIdea(draft.idea.id) },
        )
    }
    if (editingList && current != null) {
        ListDialog(
            current, categories, onDismiss = { editingList = false },
            onDelete = { confirmDelete = true },
        ) { vm.saveList(it); editingList = false }
    }
    if (confirmDelete && current != null) {
        ConfirmDialog(
            title = stringResource(R.string.delete_list_ideas, current.name, ideas.size),
            onConfirm = { vm.deleteList(current.id); onBack() },
            onDismiss = { confirmDelete = false },
        )
    }
}
