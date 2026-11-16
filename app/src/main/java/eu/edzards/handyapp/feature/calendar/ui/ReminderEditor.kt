package eu.edzards.handyapp.feature.calendar.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.SingleChoiceButtonGroup
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.NotificationOffsetPicker
import eu.edzards.handyapp.core.ui.TimePickerButton
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val units = listOf(
    ChronoUnit.HOURS to R.string.unit_hours,
    ChronoUnit.DAYS to R.string.unit_days,
    ChronoUnit.WEEKS to R.string.unit_weeks,
    ChronoUnit.MONTHS to R.string.unit_months,
)
private val types = listOf(
    ReminderType.ONCE to R.string.type_once,
    ReminderType.FIXED_TIME to R.string.type_fixed,
    ReminderType.COOLDOWN to R.string.type_cooldown,
)

/** Create or edit a reminder; one-shot by default, repeating on a fixed grid or a cooldown on demand. */
@Composable
fun ReminderEditor(draft: ReminderDraft, vm: ReminderViewModel) {
    val existing = draft.existing
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }

    val anchorTime = existing?.anchorAt?.atZone(ZoneId.systemDefault())?.toLocalTime() ?: LocalTime.of(9, 0)
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: ReminderType.ONCE) }
    var amount by remember { mutableStateOf((existing?.intervalAmount ?: 1).toString()) }
    var unit by remember { mutableStateOf(existing?.intervalUnit ?: ChronoUnit.DAYS) }
    var date by remember { mutableStateOf(draft.date) }
    var minute by remember { mutableStateOf(anchorTime.hour * 60 + anchorTime.minute) }
    var offsets by remember { mutableStateOf(draft.offsets) }
    var pickingDate by remember { mutableStateOf(false) }
    val amountValue = amount.toIntOrNull()?.takeIf { it > 0 }
    val repeats = type != ReminderType.ONCE

    EditorDialog(
        onDismiss = vm::closeEditor,
        onSave = { vm.save(existing, title.trim(), type, amountValue ?: 1, unit, date, minute, offsets) },
        title = stringResource(if (existing == null) R.string.add_reminder else R.string.edit_reminder),
        saveEnabled = title.isNotBlank() && (!repeats || amountValue != null),
        onDelete = existing?.let { { vm.delete(it.id) } },
    ) {
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.reminder_title)) }, singleLine = true)
        SingleChoiceButtonGroup(types.map { it.first }, type, { type = it }, { stringResource(types.toMap().getValue(it)) })
        if (type != ReminderType.COOLDOWN) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickingDate = true }) { Text(date.format(dateFormatter)) }
                TimePickerButton(LocalTime.of(minute / 60, minute % 60), { minute = it.hour * 60 + it.minute })
            }
        }
        if (repeats) {
            OutlinedTextField(
                amount, { amount = it }, label = { Text(stringResource(R.string.every)) }, singleLine = true,
                isError = amountValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            SingleChoiceButtonGroup(units.map { it.first }, unit, { unit = it }, { stringResource(units.toMap().getValue(it)) })
        }
        NotificationOffsetPicker(offsets, { offsets = it })
    }
    if (pickingDate) DatePickerFor(date, { date = it }) { pickingDate = false }
}
