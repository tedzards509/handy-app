package eu.edzards.handyapp.feature.reminders.ui

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.notification.ui.DiaryNotificationDialog
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.AddFab
import eu.edzards.handyapp.core.ui.ChoiceChips
import eu.edzards.handyapp.core.ui.EditorDialog
import eu.edzards.handyapp.core.ui.NotificationOffsetPicker
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.core.ui.TimePickerButton
import eu.edzards.handyapp.core.ui.rememberHaptics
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
    val haptics = rememberHaptics()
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
            AddFab(stringResource(R.string.add_reminder), { creating = true })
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
                        IconButton({ haptics.confirm(); vm.complete(reminder.id) }) {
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
    val amountValue = amount.toIntOrNull()?.takeIf { it > 0 }

    EditorDialog(
        onDismiss = onDismiss,
        onSave = { onSave(title.trim(), type, amountValue!!, unit, minute, offsets); onDismiss() },
        title = stringResource(if (existing == null) R.string.add_reminder else R.string.edit_reminder),
        saveEnabled = title.isNotBlank() && amountValue != null,
        onDelete = existing?.let { { onDelete(); onDismiss() } },
    ) {
        OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.reminder_title)) }, singleLine = true)
        ChoiceChips(
            listOf(ReminderType.FIXED_TIME, ReminderType.COOLDOWN),
            type,
            { type = it },
            { stringResource(if (it == ReminderType.FIXED_TIME) R.string.type_fixed else R.string.type_cooldown) },
        )
        OutlinedTextField(
            amount, { amount = it }, label = { Text(stringResource(R.string.every)) }, singleLine = true,
            isError = amountValue == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        ChoiceChips(units.map { it.first }, unit, { unit = it }, { stringResource(units.toMap().getValue(it)) })
        NotificationOffsetPicker(offsets, { offsets = it })
        if (type == ReminderType.FIXED_TIME) {
            TimePickerButton(LocalTime.of(minute / 60, minute % 60), { minute = it.hour * 60 + it.minute })
        }
    }
}
