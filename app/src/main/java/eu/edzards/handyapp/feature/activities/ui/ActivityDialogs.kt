package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ChoiceChips
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.calendar.domain.Category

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
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onSave((existing ?: ActivityList(name = "")).copy(name = name.trim(), categoryId = categoryId, scratchpad = scratchpad)) },
        saveEnabled = name.isNotBlank(),
        onDelete = onDelete,
    ) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
        ChoiceChips(
            categories.map { it.id },
            categoryId,
            { categoryId = if (categoryId == it) null else it },
            { id -> categories.first { it.id == id }.name },
        )
        OutlinedTextField(scratchpad, { scratchpad = it }, label = { Text(stringResource(R.string.scratchpad)) }, minLines = 3)
    }
}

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
    EditorDialog(
        onDismiss = onDismiss,
        onSave = {
            val base = existing ?: ActivityIdea(listId = listId.orEmpty(), title = "")
            onSave(base.copy(listId = listId.orEmpty(), title = title.trim(), description = description, motivation = motivation.toInt()))
        },
        saveEnabled = title.isNotBlank() && listId != null,
        onDelete = onDelete,
    ) {
        if (existing == null && lists.size > 1) {
            ChoiceChips(lists.map { it.id }, listId, { listId = it }, { id -> lists.first { it.id == id }.name })
        }
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.note_title)) }, singleLine = true)
        OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.idea_description)) }, minLines = 2)
        Text(stringResource(R.string.idea_motivation, motivation.toInt()))
        Slider(motivation, { motivation = it }, valueRange = 0f..100f)
    }
}
