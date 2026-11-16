package eu.edzards.handyapp.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R

@Composable
fun reminderText(minutes: Int): String = when {
    minutes == 0 -> stringResource(R.string.reminder_at_start)
    minutes % 1440 == 0 -> pluralStringResource(R.plurals.reminder_days, minutes / 1440, minutes / 1440)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.reminder_hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.reminder_minutes, minutes, minutes)
}

val REMINDER_PRESETS = listOf(0, 5, 10, 15, 30, 60, 120, 1440, 2880, 10080)
