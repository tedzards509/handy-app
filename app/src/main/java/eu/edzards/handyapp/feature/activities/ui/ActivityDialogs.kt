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
import eu.edzards.handyapp.core.ui.SingleChoiceButtonGroup
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.MAX_MOTIVATION
import eu.edzards.handyapp.feature.activities.domain.MIN_MOTIVATION
import eu.edzards.handyapp.feature.calendar.domain.Category
import kotlin.math.roundToInt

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
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onSave((existing ?: ActivityList(name = "")).copy(name = name.trim(), categoryId = categoryId)) },
        title = stringResource(if (existing == null) R.string.new_activity_list else R.string.edit_activity_list),
        saveEnabled = name.isNotBlank(),
        onDelete = onDelete,
    ) {
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
        SingleChoiceButtonGroup(
            categories.map { it.id },
            categoryId,
            { categoryId = if (categoryId == it) null else it },
            { id -> categories.first { it.id == id }.name },
            connected = false,
        )
    }
}

@Composable
fun IdeaDialog(
    existing: ActivityIdea,
    onDismiss: () -> Unit,
    onSave: (ActivityIdea) -> Unit,
    onDelete: () -> Unit,
) {
    var title by remember { mutableStateOf(existing.title) }
    var ideas by remember { mutableStateOf(existing.ideas) }
    var motivation by remember { mutableFloatStateOf(existing.motivation.toFloat()) }
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onSave(existing.copy(title = title.trim(), ideas = ideas, motivation = motivation.roundToInt())) },
        saveEnabled = title.isNotBlank(),
        onDelete = onDelete,
    ) {
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.idea_title)) }, singleLine = true)
        OutlinedTextField(ideas, { ideas = it }, label = { Text(stringResource(R.string.idea_ideas)) }, minLines = 2)
        Text(stringResource(R.string.idea_motivation, motivation.roundToInt()))
        Slider(motivation, { motivation = it }, valueRange = MIN_MOTIVATION.toFloat()..MAX_MOTIVATION.toFloat(), steps = MAX_MOTIVATION - MIN_MOTIVATION - 1)
    }
}
