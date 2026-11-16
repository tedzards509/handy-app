package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.calendar.domain.Category

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListDialog(
    existing: ActivityList?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (ActivityList) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var categoryId by remember { mutableStateOf(existing?.categoryId) }
    var scratchpad by remember { mutableStateOf(existing?.scratchpad.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { onSave((existing ?: ActivityList(name = "")).copy(name = name.trim(), categoryId = categoryId, scratchpad = scratchpad)) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Column {
                TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
                if (onDelete != null) TextButton(onDelete) { Text(stringResource(R.string.delete)) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach {
                        FilterChip(
                            selected = categoryId == it.id,
                            onClick = { categoryId = if (categoryId == it.id) null else it.id },
                            label = { Text(it.name) },
                        )
                    }
                }
                OutlinedTextField(scratchpad, { scratchpad = it }, label = { Text(stringResource(R.string.scratchpad)) }, minLines = 3)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IdeaDialog(
    existing: ActivityIdea?,
    lists: List<ActivityList>,
    onDismiss: () -> Unit,
    onSave: (ActivityIdea) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var motivation by remember { mutableFloatStateOf((existing?.motivation ?: ActivityIdea.DEFAULT_MOTIVATION).toFloat()) }
    var listId by remember { mutableStateOf(existing?.listId ?: lists.singleOrNull()?.id) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val base = existing ?: ActivityIdea(listId = listId.orEmpty(), title = "")
                    onSave(base.copy(listId = listId.orEmpty(), title = title.trim(), description = description, motivation = motivation.toInt()))
                },
                enabled = title.isNotBlank() && listId != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Column {
                TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
                if (onDelete != null) TextButton(onDelete) { Text(stringResource(R.string.delete)) }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (existing == null && lists.size > 1) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        lists.forEach { FilterChip(listId == it.id, { listId = it.id }, label = { Text(it.name) }) }
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.note_title)) }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.idea_description)) }, minLines = 2)
                Text(stringResource(R.string.idea_motivation, motivation.toInt()))
                Slider(motivation, { motivation = it }, valueRange = 0f..100f)
            }
        },
    )
}
