package eu.edzards.handyapp.feature.reminders.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.notification.ui.DiaryNotificationDialog
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.core.ui.REMINDER_PRESETS
import eu.edzards.handyapp.core.ui.TimePickerDialog
import eu.edzards.handyapp.core.ui.reminderText
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderType
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

private val units = listOf(
    ChronoUnit.HOURS to R.string.unit_hours,
    ChronoUnit.DAYS to R.string.unit_days,
    ChronoUnit.WEEKS to R.string.unit_weeks,
    ChronoUnit.MONTHS to R.string.unit_months,
)
private val dueFormat = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@Composable
fun RemindersScreen(onOpenDrawer: () -> Unit) {
    val vm = appViewModel { RemindersViewModel(reminderRepository, notificationRuleRepository, notificationScheduler, clock) }
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val diaryRule by vm.diaryRule.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var creating by remember { mutableStateOf(false) }
    var diaryDialog by remember { mutableStateOf(false) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }

    ScreenScaffold(
        title = stringResource(R.string.nav_reminders),
        onOpenDrawer = onOpenDrawer,
        actions = {
            IconButton({ diaryDialog = true }) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = stringResource(R.string.diary_notification))
            }
        },
        floatingActionButton = {
            FloatingActionButton({ creating = true }) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_reminder)) }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            items(reminders, key = { it.id }) { reminder ->
                ListItem(
                    headlineContent = { Text(reminder.title) },
                    supportingContent = {
                        Text(dueFormat.format(reminder.nextDueAt.atZone(ZoneId.systemDefault())))
                    },
                    trailingContent = {
                        IconButton({ vm.complete(reminder.id) }) {
                            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.reminder_done))
                        }
                    },
                    modifier = Modifier.clickable { editing = reminder },
                )
            }
        }
    }

    if (creating || editing != null) {
        val offsets by produceState<List<Int>?>(null, editing?.id) { value = editing?.let { vm.offsets(it.id) } ?: emptyList() }
        offsets?.let { initialOffsets ->
        ReminderDialog(
            existing = editing,
            initialOffsets = initialOffsets,
            onSave = { title, type, amount, unit, minute, offs -> vm.save(editing, title, type, amount, unit, minute, offs) },
            onDelete = { editing?.let { vm.delete(it.id) } },
            onDismiss = { creating = false; editing = null },
        )
        }
    }
    if (diaryDialog) {
        DiaryNotificationDialog(
            enabled = diaryRule?.enabled ?: false,
            minuteOfDay = diaryRule?.minuteOfDay ?: (21 * 60),
            onSave = { enabled, minute -> vm.saveDiary(enabled, minute); diaryDialog = false },
            onDismiss = { diaryDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderDialog(
    existing: Reminder?,
    initialOffsets: List<Int>,
    onSave: (String, ReminderType, Int, ChronoUnit, Int, List<Int>) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val anchorTime = existing?.anchorAt?.atZone(zone)?.toLocalTime() ?: LocalTime.of(9, 0)
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: ReminderType.FIXED_TIME) }
    var amount by remember { mutableStateOf((existing?.intervalAmount ?: 1).toString()) }
    var unit by remember { mutableStateOf(existing?.intervalUnit ?: ChronoUnit.DAYS) }
    var minute by remember { mutableStateOf(anchorTime.hour * 60 + anchorTime.minute) }
    var offsets by remember { mutableStateOf(initialOffsets) }
    var picking by remember { mutableStateOf(false) }
    val amountValue = amount.toIntOrNull()?.takeIf { it > 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.add_reminder else R.string.edit_reminder)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.reminder_title)) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == ReminderType.FIXED_TIME, { type = ReminderType.FIXED_TIME }, { Text(stringResource(R.string.type_fixed)) })
                    FilterChip(type == ReminderType.COOLDOWN, { type = ReminderType.COOLDOWN }, { Text(stringResource(R.string.type_cooldown)) })
                }
                OutlinedTextField(
                    amount, { amount = it }, label = { Text(stringResource(R.string.every)) }, singleLine = true,
                    isError = amountValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    units.forEach { (value, label) -> FilterChip(unit == value, { unit = value }, { Text(stringResource(label)) }) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    REMINDER_PRESETS.forEach { minutes ->
                        FilterChip(
                            minutes in offsets,
                            { offsets = if (minutes in offsets) offsets - minutes else (offsets + minutes).sorted() },
                            { Text(reminderText(minutes)) },
                        )
                    }
                }
                if (type == ReminderType.FIXED_TIME) {
                    OutlinedButton({ picking = true }) { Text(LocalTime.of(minute / 60, minute % 60).toString()) }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), type, amountValue!!, unit, minute, offsets); onDismiss() },
                enabled = title.isNotBlank() && amountValue != null,
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton({ onDelete(); onDismiss() }) { Text(stringResource(R.string.delete)) }
                TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
    if (picking) TimePickerDialog(minute, { minute = it; picking = false }, { picking = false })
}
