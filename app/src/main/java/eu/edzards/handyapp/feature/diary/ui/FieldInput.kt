package eu.edzards.handyapp.feature.diary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.MultiChoiceButtonGroup
import eu.edzards.handyapp.core.ui.SingleChoiceButtonGroup
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import eu.edzards.handyapp.feature.diary.domain.toggleOption

/** Mood values 1..5 map to these faces. */
val moodEmojis = listOf("😞", "😕", "😐", "🙂", "😄")

@Composable
fun FieldInput(
    state: FieldState,
    entryKey: String,
    archived: Boolean,
    onNumber: (Int?) -> Unit,
    onOptions: (List<String>) -> Unit,
    onText: (String) -> Unit,
) {
    val field = state.field
    val value = state.value
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (archived) "${field.label} (${stringResource(R.string.diary_archived_field)})" else field.label,
            style = MaterialTheme.typography.titleMedium,
        )
        FieldControl(field, value, entryKey, onNumber, onOptions, onText)
    }
}

/** The input for [field] alone; also used as the type preview in the field editor. */
@Composable
fun FieldControl(
    field: DiaryField,
    value: DiaryValue?,
    entryKey: String,
    onNumber: (Int?) -> Unit,
    onOptions: (List<String>) -> Unit,
    onText: (String) -> Unit,
) {
    when (field.type) {
        DiaryFieldType.SCALE, DiaryFieldType.MOOD -> {
            val labels = if (field.type == DiaryFieldType.MOOD) moodEmojis else (1..10).map { "$it" }
            SingleChoiceButtonGroup(
                labels.indices.map { it + 1 },
                value?.number,
                { onNumber(if (value?.number == it) null else it) },
                { labels[it - 1] },
                Modifier.widthIn(max = (labels.size * 56).dp),
            )
        }
        DiaryFieldType.YES_NO -> {
            val labels = mapOf(1 to R.string.diary_yes, 0 to R.string.diary_no)
            SingleChoiceButtonGroup(
                labels.keys.toList(),
                value?.number,
                { onNumber(if (value?.number == it) null else it) },
                { stringResource(labels.getValue(it)) },
            )
        }
        DiaryFieldType.CHOICE -> MultiChoiceButtonGroup(
            field.options,
            field.options.filter { it.id in value?.optionIds.orEmpty() },
            { onOptions(toggleOption(field.type, value?.optionIds.orEmpty(), it.id)) },
            { it.label },
            connected = false,
        )
        DiaryFieldType.SINGLE_CHOICE -> SingleChoiceButtonGroup(
            field.options,
            field.options.firstOrNull { it.id in value?.optionIds.orEmpty() },
            { onOptions(toggleOption(field.type, value?.optionIds.orEmpty(), it.id)) },
            { it.label },
            connected = false,
        )
        DiaryFieldType.TEXT -> {
            var text by remember(field.id, entryKey) { mutableStateOf(value?.text.orEmpty()) }
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    onText(it)
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
        }
    }
}
