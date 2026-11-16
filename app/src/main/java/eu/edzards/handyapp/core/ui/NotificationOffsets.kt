package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R

@Composable
fun reminderText(minutes: Int): String = when {
    minutes == 0 -> stringResource(R.string.reminder_at_start)
    minutes % 1440 == 0 -> pluralStringResource(R.plurals.reminder_days, minutes / 1440, minutes / 1440)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.reminder_hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.reminder_minutes, minutes, minutes)
}

val REMINDER_PRESETS = listOf(0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)

/** Toggle chips for notification offsets in minutes before the start; [selected] stays sorted. */
@Composable
fun NotificationOffsetPicker(selected: List<Int>, onChange: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (REMINDER_PRESETS + selected).distinct().sorted().forEach { minutes ->
            val on = minutes in selected
            FilterChip(
                selected = on,
                onClick = {
                    haptics.toggle(!on)
                    onChange(if (on) selected - minutes else (selected + minutes).sorted())
                },
                label = { Text(reminderText(minutes)) },
            )
        }
    }
}
