package eu.edzards.handyapp.feature.diary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SelectableDates
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ScreenScaffold
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DiaryScreen(onOpenDrawer: () -> Unit) {
    var editingFields by rememberSaveable { mutableStateOf(false) }
    if (editingFields) {
        BackHandler { editingFields = false }
        FieldEditorScreen(onBack = { editingFields = false })
    } else {
        EntryScreen(onOpenDrawer, onEditFields = { editingFields = true })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryScreen(onOpenDrawer: () -> Unit, onEditFields: () -> Unit) {
    val vm = appViewModel { DiaryViewModel(diaryRepository, clock) }
    val state by vm.state.collectAsStateWithLifecycle()
    var notifying by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(
        title = stringResource(R.string.nav_diary),
        onOpenDrawer = onOpenDrawer,
        actions = {
            IconButton(onClick = { notifying = true }) {
                Icon(Icons.Outlined.NotificationsActive, contentDescription = stringResource(R.string.diary_notification))
            }
            IconButton(onClick = onEditFields) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.diary_edit_fields))
            }
        },
    ) { padding ->
        val s = state ?: return@ScreenScaffold
        Column(Modifier.padding(padding)) {
            DayNavigator(
                date = s.date,
                canGoNext = s.date < s.today,
                onPrevious = { vm.shift(-1) },
                onNext = { vm.shift(1) },
                onPick = { picking = true },
            )
            AnimatedContent(
                modifier = Modifier.weight(1f),
                targetState = s,
                contentKey = { it.date },
                transitionSpec = {
                    val dir = if (targetState.date > initialState.date) 1 else -1
                    (slideInHorizontally { it / 6 * dir } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 6 * dir } + fadeOut()) using SizeTransform(clip = false)
                },
                label = "diaryDay",
            ) { day ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(day.fields, key = { it.field.id }) { fs ->
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            FieldInput(
                                fs,
                                entryKey = day.date.toString(),
                                archived = fs.field.archived,
                                onNumber = { vm.setNumber(fs.field.id, it) },
                                onOptions = { vm.setOptions(fs.field.id, it) },
                                onText = { vm.setText(fs.field.id, it) },
                            )
                        }
                    }
                }
            }
        }
        if (notifying) {
            val nvm = appViewModel { DiaryNotificationViewModel(notificationRuleRepository, notificationScheduler) }
            val rule by nvm.rule.collectAsStateWithLifecycle()
            DiaryNotificationDialog(
                enabled = rule?.enabled ?: false,
                minuteOfDay = rule?.minuteOfDay ?: (21 * 60),
                onSave = { enabled, minute -> nvm.save(enabled, minute); notifying = false },
                onDismiss = { notifying = false },
            )
        }
        if (picking) {
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = s.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
                selectableDates = object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) =
                        Instant.ofEpochMilli(utcTimeMillis).atOffset(ZoneOffset.UTC).toLocalDate() <= s.today
                },
            )
            DatePickerDialog(
                onDismissRequest = { picking = false },
                confirmButton = {
                    TextButton(onClick = {
                        pickerState.selectedDateMillis?.let {
                            vm.goTo(Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate())
                        }
                        picking = false
                    }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
            ) { DatePicker(pickerState) }
        }
    }
}

@Composable
private fun DayNavigator(
    date: LocalDate,
    canGoNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.diary_previous_day))
        }
        TextButton(onClick = onPick, modifier = Modifier.weight(1f)) {
            Text(
                date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        IconButton(onClick = onNext, enabled = canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.diary_next_day))
        }
    }
}
