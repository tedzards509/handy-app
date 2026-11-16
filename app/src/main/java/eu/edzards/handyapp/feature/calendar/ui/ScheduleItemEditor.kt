package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.PlainTextField
import eu.edzards.handyapp.core.ui.TimePickerFor
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.durationMinutes
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/** Editor for one template item; an end time not after the start ends on the next day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleItemEditor(draft: ItemDraft, calendars: List<Calendar>, categories: List<Category>, vm: WeekTemplatesViewModel) {
    val item = draft.item
    var title by remember(draft) { mutableStateOf(item.title) }
    var kind by remember(draft) { mutableStateOf(item.kind) }
    var day by remember(draft) { mutableStateOf(item.dayOfWeek) }
    var start by remember(draft) { mutableStateOf(item.start) }
    var end by remember(draft) { mutableStateOf(item.end) }
    var categoryId by remember(draft) { mutableStateOf(item.categoryId) }
    var calendarId by remember(draft) { mutableStateOf(item.calendarId) }
    var picking by remember { mutableStateOf<Boolean?>(null) }

    fun save() = vm.saveItem(
        item.copy(
            title = slotTitle(title, kind, categories.firstOrNull { it.id == categoryId }),
            kind = kind,
            dayOfWeek = day,
            start = start,
            end = end,
            categoryId = categoryId,
            calendarId = calendarId,
        ),
    )

    Dialog(onDismissRequest = vm::closeEditor, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = vm::closeEditor) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                    },
                    actions = {
                        if (!draft.isNew) {
                            IconButton(onClick = { vm.deleteItem(item.id) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                            }
                        }
                        TextButton(onClick = ::save) { Text(stringResource(R.string.save)) }
                    },
                )
            },
        ) { padding ->
            Column(
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
            ) {
                PlainTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.event_title),
                    textStyle = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 40.dp),
                )
                HorizontalDivider()

                MenuRow(
                    icon = Icons.Outlined.Schedule,
                    text = day.displayName(),
                    color = null,
                    enabled = true,
                    options = DayOfWeek.entries.map { Triple(it, it.displayName(), null) },
                    onPick = { day = it },
                )
                FormRow(null) {
                    TextButton(onClick = { picking = true }) { Text(start.format(timeFormatter)) }
                    Text("–")
                    TextButton(onClick = { picking = false }) { Text(end.format(timeFormatter)) }
                }
                HorizontalDivider()

                KindRow(kind, enabled = true) { kind = it }
                val category = categories.firstOrNull { it.id == categoryId }
                MenuRow(
                    icon = Icons.AutoMirrored.Outlined.Label,
                    text = category?.name ?: stringResource(R.string.no_category),
                    color = category?.let { Color(it.color) },
                    enabled = true,
                    options = listOf(Triple(null, stringResource(R.string.no_category), null)) +
                        categories.map { Triple(it.id, it.name, Color(it.color)) },
                    onPick = { categoryId = it },
                )
                val local = calendars.filter { it.source == CalendarSource.LOCAL }
                val calendar = local.firstOrNull { it.id == calendarId }
                MenuRow(
                    icon = Icons.Outlined.Event,
                    text = calendar?.name ?: stringResource(R.string.default_calendar),
                    color = calendar?.let { Color(it.color) },
                    enabled = local.isNotEmpty(),
                    options = listOf(Triple(null, stringResource(R.string.default_calendar), null)) +
                        local.map { Triple(it.id, it.name, Color(it.color)) },
                    onPick = { calendarId = it },
                )
            }
        }
    }

    picking?.let { isStart ->
        TimePickerFor(if (isStart) start else end, { time: LocalTime ->
            if (isStart) {
                end = time.plusMinutes(item.copy(start = start, end = end).durationMinutes.toLong())
                start = time
            } else {
                end = time
            }
        }) { picking = null }
    }
}

private fun DayOfWeek.displayName() = getDisplayName(TextStyle.FULL, Locale.getDefault())
