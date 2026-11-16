package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.REMINDER_PRESETS
import eu.edzards.handyapp.core.ui.reminderText
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditor(draft: EventDraft, vm: CalendarViewModel) {
    val zone = vm.zone
    val event = draft.event
    val readOnly = draft.readOnly
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val defaultCalendarName = stringResource(R.string.calendar_default_name)

    val initialStart = event.start.atZone(zone).toLocalDateTime()
    val initialEnd = event.end.atZone(zone).toLocalDateTime()
    var title by remember(draft) { mutableStateOf(event.title) }
    var description by remember(draft) { mutableStateOf(event.description) }
    var allDay by remember(draft) { mutableStateOf(event.allDay) }
    var start by remember(draft) { mutableStateOf(initialStart) }
    var end by remember(draft) {
        mutableStateOf(if (event.allDay) initialEnd.minusDays(1).coerceAtLeast(initialStart) else initialEnd)
    }
    var calendarId by remember(draft) { mutableStateOf(event.calendarId) }
    var categoryId by remember(draft) { mutableStateOf(event.categoryId) }
    var kind by remember(draft) { mutableStateOf(event.kind) }
    var reminders by remember(draft) { mutableStateOf(draft.reminders) }

    val valid = if (allDay) !end.toLocalDate().isBefore(start.toLocalDate()) else end.isAfter(start)
    fun save() {
        val (s, e) = if (allDay) {
            start.toLocalDate().atStartOfDay(zone) to end.toLocalDate().plusDays(1).atStartOfDay(zone)
        } else {
            start.atZone(zone) to end.atZone(zone)
        }
        vm.save(
            draft.copy(
                event = event.copy(
                    title = slotTitle(title, kind, categories.firstOrNull { it.id == categoryId }),
                    kind = kind,
                    description = description.trim(),
                    allDay = allDay,
                    start = s.toInstant(),
                    end = e.toInstant(),
                    calendarId = calendarId,
                    categoryId = categoryId,
                ),
                reminders = reminders,
            ),
            defaultCalendarName,
        )
    }
    fun moveStart(newStart: LocalDateTime) {
        end = end.plus(Duration.between(start, newStart))
        start = newStart
    }

    Dialog(onDismissRequest = vm::closeEditor, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = vm::closeEditor) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                    },
                    actions = {
                        if (!draft.isNew && !readOnly) {
                            IconButton(onClick = { vm.delete(event.id) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                            }
                        }
                        if (!readOnly) {
                            TextButton(onClick = ::save, enabled = valid) { Text(stringResource(R.string.save)) }
                        }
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
                PlainField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = stringResource(R.string.event_title),
                    readOnly = readOnly,
                    textStyle = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 40.dp),
                )
                HorizontalDivider()

                FormRow(Icons.Outlined.Schedule) {
                    Text(stringResource(R.string.all_day), Modifier.weight(1f))
                    Switch(checked = allDay, onCheckedChange = { allDay = it }, enabled = !readOnly)
                }
                DateTimeRow(start, allDay, readOnly, onDate = { moveStart(it.atTime(start.toLocalTime())) }, onTime = {
                    moveStart(start.toLocalDate().atTime(it))
                })
                DateTimeRow(end, allDay, readOnly, isError = !valid, onDate = { end = it.atTime(end.toLocalTime()) }, onTime = {
                    end = end.toLocalDate().atTime(it)
                })
                HorizontalDivider()

                val local = calendars.filter { it.source == CalendarSource.LOCAL }
                val calendar = calendars.firstOrNull { it.id == calendarId }
                MenuRow(
                    icon = Icons.Outlined.Event,
                    text = calendar?.name ?: defaultCalendarName,
                    color = calendar?.let { Color(it.color) },
                    enabled = !readOnly && local.size > 1,
                    options = local.map { Triple(it.id, it.name, Color(it.color)) },
                    onPick = { calendarId = it },
                )
                KindRow(kind, enabled = !readOnly) { kind = it }
                if (!readOnly || categoryId != null) {
                    val category = categories.firstOrNull { it.id == categoryId }
                    MenuRow(
                        icon = Icons.AutoMirrored.Outlined.Label,
                        text = category?.name ?: stringResource(R.string.no_category),
                        color = category?.let { Color(it.color) },
                        enabled = !readOnly,
                        options = listOf(Triple(null, stringResource(R.string.no_category), null)) +
                            categories.map { Triple(it.id, it.name, Color(it.color)) },
                        onPick = { categoryId = it },
                    )
                }
                HorizontalDivider()

                if (!readOnly) {
                    reminders.forEachIndexed { index, minutes ->
                        FormRow(Icons.Outlined.Notifications.takeIf { index == 0 }) {
                            Text(reminderText(minutes), Modifier.weight(1f))
                            IconButton(onClick = { reminders = reminders - minutes }) {
                                Icon(Icons.Outlined.Close, stringResource(R.string.remove))
                            }
                        }
                    }
                    MenuRow(
                        icon = Icons.Outlined.Notifications.takeIf { reminders.isEmpty() },
                        text = stringResource(R.string.add_notification),
                        color = null,
                        enabled = true,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        options = REMINDER_PRESETS.filter { it !in reminders }.map { Triple(it, reminderText(it), null) },
                        onPick = { reminders = (reminders + it).sorted() },
                    )
                    HorizontalDivider()
                }

                Row(Modifier.padding(start = 16.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Notes,
                        contentDescription = null,
                        modifier = Modifier.padding(top = 16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PlainField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = stringResource(R.string.description),
                        readOnly = readOnly,
                        singleLine = false,
                    )
                }
            }
        }
    }
}

@Composable
fun PlainField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = textStyle) },
        readOnly = readOnly,
        singleLine = singleLine,
        textStyle = textStyle,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FormRow(icon: ImageVector?, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(40.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

@Composable
private fun DateTimeRow(
    value: LocalDateTime,
    allDay: Boolean,
    readOnly: Boolean,
    isError: Boolean = false,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    FormRow(null) {
        TextButton(onClick = { pickDate = true }, enabled = !readOnly, modifier = Modifier.weight(1f)) {
            Text(value.toLocalDate().format(dateFormatter), color = color, modifier = Modifier.fillMaxWidth())
        }
        if (!allDay) {
            TextButton(onClick = { pickTime = true }, enabled = !readOnly) {
                Text(value.toLocalTime().format(timeFormatter), color = color)
            }
        }
    }
    if (pickDate) DatePickerFor(value.toLocalDate(), onDate) { pickDate = false }
    if (pickTime) TimePickerFor(value.toLocalTime(), onTime) { pickTime = false }
}

@Composable
fun <T> MenuRow(
    icon: ImageVector?,
    text: String,
    color: Color?,
    enabled: Boolean,
    options: List<Triple<T, String, Color?>>,
    onPick: (T) -> Unit,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled) { open = true }
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(40.dp)) {
                if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (color != null) {
                ColorDot(color)
                Spacer(Modifier.width(12.dp))
            }
            Text(text, color = textColor)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, label, optionColor) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = optionColor?.let { { ColorDot(it) } },
                    onClick = {
                        open = false
                        onPick(value)
                    },
                )
            }
        }
    }
}

@Composable
fun KindRow(kind: EventKind, enabled: Boolean, onPick: (EventKind) -> Unit) {
    val labels = mapOf(EventKind.EVENT to stringResource(R.string.kind_event), EventKind.SLOT to stringResource(R.string.kind_slot))
    MenuRow(
        icon = Icons.Outlined.Category,
        text = labels.getValue(kind),
        color = null,
        enabled = enabled,
        options = labels.map { (value, label) -> Triple(value, label, null) },
        onPick = onPick,
    )
}

/** A slot without its own title is named after its category. */
fun slotTitle(title: String, kind: EventKind, category: Category?) =
    title.trim().ifEmpty { if (kind == EventKind.SLOT) category?.name.orEmpty() else "" }

@Composable
fun ColorDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(14.dp).background(color, CircleShape))
}
