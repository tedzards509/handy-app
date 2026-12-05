package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import java.time.temporal.ChronoUnit

/** Units offered for a custom offset; an offset is shown in the largest unit that divides it evenly. */
val OFFSET_UNITS = listOf(ChronoUnit.MINUTES, ChronoUnit.HOURS, ChronoUnit.DAYS, ChronoUnit.WEEKS)

val REMINDER_PRESETS = listOf(0, 5, 15, 30, 60, 1440, 10080)

internal fun ChronoUnit.minutes(): Int = duration.toMinutes().toInt()

/** [minutes] as a count of the largest [OFFSET_UNITS] unit that divides it evenly: 1800 is 30 hours. */
fun splitOffset(minutes: Int): Pair<Int, ChronoUnit> =
    OFFSET_UNITS.last { minutes % it.minutes() == 0 }.let { minutes / it.minutes() to it }

@Composable
fun reminderText(minutes: Int): String {
    if (minutes == 0) return stringResource(R.string.reminder_at_start)
    val (count, unit) = splitOffset(minutes)
    val plural = when (unit) {
        ChronoUnit.WEEKS -> R.plurals.reminder_weeks
        ChronoUnit.DAYS -> R.plurals.reminder_days
        ChronoUnit.HOURS -> R.plurals.reminder_hours
        else -> R.plurals.reminder_minutes
    }
    return pluralStringResource(plural, count, count)
}

/**
 * Active notification offsets (minutes before the start), each removable, and an add button with presets and a
 * custom number of one unit. [selected] stays sorted and distinct.
 */
@Composable
fun NotificationOffsetPicker(selected: List<Int>, onChange: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    fun add(minutes: Int) {
        haptics.tick()
        onChange((selected + minutes).distinct().sorted())
    }

    Column(modifier) {
        selected.forEach { minutes ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(reminderText(minutes), Modifier.weight(1f))
                IconButton(onClick = { haptics.reject(); onChange(selected - minutes) }) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.remove))
                }
            }
        }
        Box {
            TextButton(onClick = { menuOpen = true }) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_notification))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                REMINDER_PRESETS.filter { it !in selected }.forEach { minutes ->
                    DropdownMenuItem(text = { Text(reminderText(minutes)) }, onClick = { menuOpen = false; add(minutes) })
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.custom_time)) },
                    onClick = { menuOpen = false; customOpen = true },
                )
            }
        }
    }
    if (customOpen) CustomOffsetDialog(onDismiss = { customOpen = false }) { customOpen = false; add(it) }
}

@Composable
private fun CustomOffsetDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var amount by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(ChronoUnit.HOURS) }
    val count = amount.toIntOrNull()?.takeIf { it > 0 }
    val labels = mapOf(
        ChronoUnit.MINUTES to R.string.unit_minutes,
        ChronoUnit.HOURS to R.string.unit_hours,
        ChronoUnit.DAYS to R.string.unit_days,
        ChronoUnit.WEEKS to R.string.unit_weeks,
    )
    EditorDialog(
        onDismiss = onDismiss,
        onSave = { count?.let { onConfirm(it * unit.minutes()) } },
        title = stringResource(R.string.custom_time),
        saveEnabled = count != null,
    ) {
        OutlinedTextField(
            amount,
            // Four digits keep the largest value (9999 weeks) far inside Int minutes.
            { new -> if (new.length <= 4 && new.all { it.isDigit() }) amount = new },
            label = { Text(stringResource(R.string.amount)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        SingleChoiceButtonGroup(OFFSET_UNITS, unit, { unit = it }, { stringResource(labels.getValue(it)) })
    }
}
