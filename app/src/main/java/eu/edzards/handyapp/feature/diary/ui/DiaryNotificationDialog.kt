package eu.edzards.handyapp.feature.diary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.TimePickerButton
import eu.edzards.handyapp.core.ui.rememberHaptics
import java.time.LocalTime

@Composable
fun DiaryNotificationDialog(
    enabled: Boolean,
    minuteOfDay: Int,
    onSave: (enabled: Boolean, minuteOfDay: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberHaptics()
    // Keyed: the rule loads after the dialog opens, and its values must replace the defaults.
    var on by remember(enabled) { mutableStateOf(enabled) }
    var minute by remember(minuteOfDay) { mutableStateOf(minuteOfDay) }
    EditorDialog(onDismiss = onDismiss, onSave = { onSave(on, minute) }, title = stringResource(R.string.diary_notification)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TimePickerButton(LocalTime.of(minute / 60, minute % 60), { minute = it.hour * 60 + it.minute })
            Switch(on, { haptics.toggle(it); on = it })
        }
    }
}
