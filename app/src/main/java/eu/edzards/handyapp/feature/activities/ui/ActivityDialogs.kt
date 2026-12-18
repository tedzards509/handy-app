package eu.edzards.handyapp.feature.activities.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.NotificationOffsetPicker
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.core.ui.rememberSkeletonFormatter
import java.time.LocalDate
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

/** An activity with its optional deadline date and the deadline's notifications. */
@Composable
fun IdeaDialog(
    draft: IdeaDraft,
    onDismiss: () -> Unit,
    onSave: (IdeaDraft) -> Unit,
    onDelete: () -> Unit,
) {
    val existing = draft.idea
    var title by remember { mutableStateOf(existing.title) }
    var ideas by remember { mutableStateOf(existing.ideas) }
    var motivation by remember { mutableFloatStateOf(existing.motivation.toFloat()) }
    var deadline by remember { mutableStateOf(draft.deadline) }
    var reminders by remember { mutableStateOf(draft.reminders) }
    var pickingDate by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    EditorDialog(
        onDismiss = onDismiss,
        onSave = {
            onSave(IdeaDraft(existing.copy(title = title.trim(), ideas = ideas, motivation = motivation.roundToInt()), deadline, reminders))
        },
        saveEnabled = title.isNotBlank(),
        onDelete = onDelete,
    ) {
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.idea_title)) }, singleLine = true)
        OutlinedTextField(ideas, { ideas = it }, label = { Text(stringResource(R.string.idea_ideas)) }, minLines = 2)
        Text(stringResource(R.string.idea_motivation, motivation.roundToInt()))
        Slider(motivation, { motivation = it }, valueRange = MIN_MOTIVATION.toFloat()..MAX_MOTIVATION.toFloat(), steps = MAX_MOTIVATION - MIN_MOTIVATION - 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Event, contentDescription = null)
            TextButton({ pickingDate = true }, Modifier.weight(1f)) {
                Text(deadline?.format(rememberSkeletonFormatter("yMMMd")) ?: stringResource(R.string.deadline), Modifier.fillMaxWidth())
            }
            if (deadline != null) {
                IconButton({ haptics.reject(); deadline = null }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear_deadline)) }
            }
        }
        if (deadline != null) {
            Row {
                Icon(Icons.Outlined.Notifications, contentDescription = null, Modifier.padding(top = 12.dp))
                NotificationOffsetPicker(reminders, { reminders = it })
            }
        }
    }
    if (pickingDate) {
        DatePickerFor(deadline ?: LocalDate.now(), { deadline = it }, onDismiss = { pickingDate = false })
    }
}
