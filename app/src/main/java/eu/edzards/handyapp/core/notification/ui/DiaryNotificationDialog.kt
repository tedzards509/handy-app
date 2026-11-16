package eu.edzards.handyapp.core.notification.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.TimePickerDialog
import java.time.LocalTime

@Composable
fun DiaryNotificationDialog(
    enabled: Boolean,
    minuteOfDay: Int,
    onSave: (enabled: Boolean, minuteOfDay: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var on by remember { mutableStateOf(enabled) }
    var minute by remember { mutableStateOf(minuteOfDay) }
    var picking by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diary_notification)) },
        text = {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                OutlinedButton({ picking = true }) { Text(LocalTime.of(minute / 60, minute % 60).toString()) }
                Switch(on, { on = it })
            }
        },
        confirmButton = { TextButton({ onSave(on, minute) }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (picking) TimePickerDialog(minute, { minute = it; picking = false }, { picking = false })
}
