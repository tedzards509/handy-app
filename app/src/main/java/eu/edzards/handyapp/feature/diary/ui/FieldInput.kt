package eu.edzards.handyapp.feature.diary.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType

/** Mood values 1..5 map to these faces. */
val moodEmojis = listOf("😞", "😕", "😐", "🙂", "😄")

private fun HapticFeedback.tick() = performHapticFeedback(HapticFeedbackType.TextHandleMove)

@OptIn(ExperimentalMaterial3Api::class)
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
    val haptics = LocalHapticFeedback.current
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (archived) "${field.label} (${stringResource(R.string.diary_archived_field)})" else field.label,
            style = MaterialTheme.typography.titleMedium,
        )
        when (field.type) {
            DiaryFieldType.SCALE -> NumberRow((1..10).map { "$it" }, value?.number) {
                haptics.tick()
                onNumber(it)
            }
            DiaryFieldType.MOOD -> NumberRow(moodEmojis, value?.number) {
                haptics.tick()
                onNumber(it)
            }
            DiaryFieldType.YES_NO -> SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(1 to R.string.diary_yes, 0 to R.string.diary_no).forEachIndexed { i, (n, label) ->
                    SegmentedButton(
                        selected = value?.number == n,
                        onClick = {
                            haptics.tick()
                            onNumber(if (value?.number == n) null else n)
                        },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(stringResource(label)) }
                }
            }
            DiaryFieldType.CHOICE -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val selected = value?.optionIds.orEmpty()
                field.options.forEach { option ->
                    FilterChip(
                        selected = option.id in selected,
                        onClick = {
                            haptics.tick()
                            onOptions(if (option.id in selected) selected - option.id else selected + option.id)
                        },
                        label = { Text(option.label) },
                    )
                }
            }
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
}

/** Selectable 1-based labels; tapping the selected one clears it. */
@Composable
private fun NumberRow(labels: List<String>, selected: Int?, onSelect: (Int?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEachIndexed { i, label ->
            val n = i + 1
            val isSelected = selected == n
            val color by animateColorAsState(
                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                label = "numberBg",
            )
            Surface(
                color = color,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .selectable(isSelected, role = Role.RadioButton) { onSelect(if (isSelected) null else n) },
            ) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
