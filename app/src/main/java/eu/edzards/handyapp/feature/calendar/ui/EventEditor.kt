package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EmojiObjects
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.SingleChoiceButtonGroup
import eu.edzards.handyapp.core.ui.COLOR_PRESETS
import eu.edzards.handyapp.core.ui.NameColorDialog
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.ColorDot
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.NotificationOffsetPicker
import eu.edzards.handyapp.core.ui.PlainTextField
import eu.edzards.handyapp.core.ui.TimePickerFor
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Composable
fun EventEditor(draft: EventDraft, vm: CalendarViewModel) {
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val defaultCalendarName = stringResource(R.string.calendar_default_name)
    val filler = appViewModel(key = "slotFill") { SlotFillViewModel(activityRepository) }
    DisposableEffect(filler) { onDispose(filler::cancel) }
    EventEditor(
        draft = draft,
        calendars = calendars,
        categories = categories,
        zone = vm.zone,
        onSave = { vm.save(it, defaultCalendarName) },
        onDelete = vm::delete,
        onDismiss = vm::closeEditor,
        onAddCategory = vm::saveCategory,
        filler = filler,
    )
}

/**
 * Event and slot editor. [template] edits a week template item drawn on the template week: a weekday instead of
 * dates, at most a day long, never all-day, and the calendar may stay empty for the default one. Slots offer
 * activity suggestions only with a [filler].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditor(
    draft: EventDraft,
    calendars: List<Calendar>,
    categories: List<Category>,
    zone: ZoneId,
    onSave: (EventDraft) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddCategory: (Category) -> Unit,
    template: Boolean = false,
    filler: SlotFillViewModel? = null,
) {
    val event = draft.event
    val readOnly = draft.readOnly
    val defaultCalendarName = stringResource(if (template) R.string.default_calendar else R.string.calendar_default_name)
    val haptics = rememberHaptics()

    val initialStart = event.start.atZone(zone).toLocalDateTime()
    val initialEnd = event.end.atZone(zone).toLocalDateTime()
    var title by remember(draft) { mutableStateOf(event.title) }
    var description by remember(draft) { mutableStateOf(event.description) }
    var location by remember(draft) { mutableStateOf(event.location) }
    var allDay by remember(draft) { mutableStateOf(event.allDay) }
    var start by remember(draft) { mutableStateOf(initialStart) }
    var end by remember(draft) {
        mutableStateOf(if (event.allDay) initialEnd.minusDays(1).coerceAtLeast(initialStart) else initialEnd)
    }
    var calendarId by remember(draft) { mutableStateOf(event.calendarId) }
    var categoryId by remember(draft) { mutableStateOf(event.categoryId) }
    var kind by remember(draft) { mutableStateOf(event.kind) }
    var activityIdeaId by remember(draft) { mutableStateOf(event.activityIdeaId) }
    var activityTitle by remember(draft) { mutableStateOf(event.activityTitle) }
    var reminders by remember(draft) { mutableStateOf(draft.reminders) }
    var addingCategory by remember { mutableStateOf(false) }
    val isSlot = kind == EventKind.SLOT
    val timed = isSlot || !allDay

    val valid = if (timed) end.isAfter(start) && (!isSlot || categoryId != null) else !end.toLocalDate().isBefore(start.toLocalDate())
    fun save() {
        val (s, e) = if (timed) {
            start.atZone(zone) to end.atZone(zone)
        } else {
            start.toLocalDate().atStartOfDay(zone) to end.toLocalDate().plusDays(1).atStartOfDay(zone)
        }
        onSave(
            draft.copy(
                event = event.copy(
                    title = if (isSlot) categories.firstOrNull { it.id == categoryId }?.name.orEmpty() else title.trim(),
                    kind = kind,
                    description = if (isSlot) "" else description.trim(),
                    location = if (isSlot) "" else location.trim(),
                    allDay = !timed,
                    start = s.toInstant(),
                    end = e.toInstant(),
                    calendarId = calendarId,
                    categoryId = categoryId,
                    activityIdeaId = activityIdeaId.takeIf { isSlot },
                    activityTitle = activityTitle.takeIf { isSlot },
                ),
                reminders = reminders,
            ),
        )
    }
    fun moveStart(newStart: LocalDateTime) {
        end = end.plus(Duration.between(start, newStart))
        start = newStart
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                    },
                    actions = {
                        if (!draft.isNew && !readOnly) {
                            IconButton(onClick = { haptics.reject(); onDelete(event.id) }) {
                                Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
                            }
                        }
                        if (!readOnly) {
                            TextButton(onClick = { haptics.confirm(); save() }, enabled = valid) { Text(stringResource(R.string.save)) }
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
                if (!readOnly) {
                    KindToggle(kind, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { kind = it }
                }
                if (!isSlot) {
                    PlainTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = stringResource(R.string.event_title),
                        readOnly = readOnly,
                        textStyle = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = 40.dp),
                    )
                    HorizontalDivider()
                }

                if (isSlot || !readOnly || categoryId != null) {
                    val category = categories.firstOrNull { it.id == categoryId }
                    val noCategory = stringResource(R.string.no_category)
                    MenuRow(
                        icon = Icons.AutoMirrored.Outlined.Label,
                        label = stringResource(R.string.category),
                        text = category?.name ?: noCategory,
                        color = category?.let { Color(it.color) },
                        enabled = !readOnly,
                        options = (if (isSlot) emptyList() else listOf(Triple(null, noCategory, null))) +
                            categories.map { Triple(it.id, it.name, Color(it.color)) },
                        onPick = { categoryId = it },
                        addLabel = stringResource(R.string.add_category),
                        onAdd = { addingCategory = true },
                    )
                }
                if (isSlot && filler != null) {
                    FormRow(Icons.Outlined.EmojiObjects) {
                        Text(activityTitle ?: "", Modifier.weight(1f))
                        if (activityTitle != null) {
                            IconButton(onClick = { activityIdeaId = null; activityTitle = null }) {
                                Icon(Icons.Outlined.Close, stringResource(R.string.clear_activity))
                            }
                        }
                        TextButton(onClick = { categoryId?.let(filler::start) }, enabled = categoryId != null) {
                            Text(stringResource(R.string.fill_slot))
                        }
                    }
                }
                HorizontalDivider()

                if (template) {
                    TemplateTimeRows(start, end, onStart = ::moveStart, onEnd = { end = it })
                } else {
                    if (!isSlot) {
                        FormRow(
                            Icons.Outlined.Schedule,
                            Modifier.toggleable(allDay, enabled = !readOnly, role = Role.Switch) {
                                haptics.toggle(it)
                                allDay = it
                            },
                        ) {
                            Text(stringResource(R.string.all_day), Modifier.weight(1f))
                            Switch(checked = allDay, onCheckedChange = null, enabled = !readOnly)
                        }
                    }
                    DateTimeRow(start, !timed, readOnly, onDate = { moveStart(it.atTime(start.toLocalTime())) }, onTime = {
                        moveStart(start.toLocalDate().atTime(it))
                    })
                    DateTimeRow(end, !timed, readOnly, isError = !valid, onDate = { end = it.atTime(end.toLocalTime()) }, onTime = {
                        end = end.toLocalDate().atTime(it)
                    })
                }
                HorizontalDivider()

                if (!isSlot) {
                    val local = calendars.filter { it.source == CalendarSource.LOCAL }
                    val calendar = calendars.firstOrNull { it.id == calendarId }
                    MenuRow(
                        icon = Icons.Outlined.Event,
                        label = stringResource(R.string.calendar),
                        text = calendar?.name ?: defaultCalendarName,
                        color = calendar?.let { Color(it.color) },
                        enabled = !readOnly && local.size > if (template) 0 else 1,
                        options = (if (template) listOf(Triple("", defaultCalendarName, null)) else emptyList()) +
                            local.map { Triple(it.id, it.name, Color(it.color)) },
                        onPick = { calendarId = it },
                    )
                    if (!readOnly || location.isNotBlank()) {
                        FormRow(Icons.Outlined.LocationOn) {
                            PlainTextField(
                                value = location,
                                onValueChange = { location = it },
                                placeholder = stringResource(R.string.location),
                                readOnly = readOnly,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    HorizontalDivider()
                }

                if (!readOnly) {
                    FormRow(Icons.Outlined.Notifications) {
                        NotificationOffsetPicker(reminders, { reminders = it }, Modifier.padding(vertical = 4.dp))
                    }
                    HorizontalDivider()
                }

                if (!isSlot) {
                    FormRow(Icons.AutoMirrored.Outlined.Notes, verticalAlignment = Alignment.Top) {
                        PlainTextField(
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

    filler?.round?.let { round ->
        FillSlotDialog(
            suggestion = round.suggestion,
            onAccept = { idea ->
                haptics.confirm()
                filler.accept(idea)
                activityIdeaId = idea.id
                activityTitle = idea.title
            },
            onReject = { idea ->
                haptics.reject()
                filler.reject(idea)
            },
            onDismiss = filler::cancel,
        )
    }
    if (addingCategory) {
        NameColorDialog(
            title = stringResource(R.string.add_category),
            initialName = "",
            initialColor = COLOR_PRESETS.first(),
            showName = true,
            onDismiss = { addingCategory = false },
            onConfirm = { name, color ->
                val category = Category(name = name, color = color)
                onAddCategory(category)
                categoryId = category.id
                addingCategory = false
            },
        )
    }
}

@Composable
private fun KindToggle(kind: EventKind, modifier: Modifier, onPick: (EventKind) -> Unit) {
    val labels = mapOf(EventKind.EVENT to R.string.kind_event, EventKind.SLOT to R.string.kind_slot)
    SingleChoiceButtonGroup(labels.keys.toList(), kind, { if (kind != it) onPick(it) }, { stringResource(labels.getValue(it)) }, modifier)
}

/** Accept/reject one activity suggestion for a slot; [suggestion] null means none are left. */
@Composable
internal fun FillSlotDialog(
    suggestion: ActivityIdea?,
    onAccept: (ActivityIdea) -> Unit,
    onReject: (ActivityIdea) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(suggestion?.title ?: stringResource(R.string.no_more_suggestions)) },
        text = suggestion?.ideas?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        confirmButton = {
            if (suggestion != null) {
                Button(onClick = { onAccept(suggestion) }) { Text(stringResource(R.string.accept)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = suggestion?.let { { TextButton(onClick = { onReject(it) }) { Text(stringResource(R.string.reject)) } } },
    )
}

/** Editor row with a leading [icon] column; a top-aligned row lowers the icon to a text field's first line. */
@Composable
internal fun FormRow(
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = verticalAlignment,
    ) {
        Box(Modifier.width(40.dp).padding(top = if (verticalAlignment == Alignment.Top) 16.dp else 0.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        content()
    }
}

/** Weekday, start and end time of a template item; an end not after the start lies on the next day. */
@Composable
private fun TemplateTimeRows(start: LocalDateTime, end: LocalDateTime, onStart: (LocalDateTime) -> Unit, onEnd: (LocalDateTime) -> Unit) {
    var picking by remember { mutableStateOf<Boolean?>(null) }
    MenuRow(
        icon = Icons.Outlined.Schedule,
        label = stringResource(R.string.weekday),
        text = start.dayOfWeek.displayName(),
        color = null,
        enabled = true,
        options = DayOfWeek.entries.map { Triple(it, it.displayName(), null) },
        onPick = { onStart(start.with(it)) },
    )
    FormRow(null) {
        TextButton(onClick = { picking = true }) { Text(start.toLocalTime().format(timeFormatter)) }
        Text(stringResource(R.string.range_separator))
        TextButton(onClick = { picking = false }) { Text(end.toLocalTime().format(timeFormatter)) }
    }
    picking?.let { isStart ->
        TimePickerFor(if (isStart) start.toLocalTime() else end.toLocalTime(), { time ->
            if (isStart) {
                onStart(start.toLocalDate().atTime(time))
            } else {
                onEnd(start.toLocalDate().atTime(time).let { if (it.isAfter(start)) it else it.plusDays(1) })
            }
        }) { picking = null }
    }
}

private fun DayOfWeek.displayName() = getDisplayName(TextStyle.FULL, Locale.getDefault())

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
internal fun <T> MenuRow(
    icon: ImageVector?,
    label: String,
    text: String,
    color: Color?,
    enabled: Boolean,
    options: List<Triple<T, String, Color?>>,
    onPick: (T) -> Unit,
    addLabel: String? = null,
    onAdd: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClickLabel = label, role = Role.DropdownList) { open = true }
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
            Text(text)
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
            if (onAdd != null && addLabel != null) {
                if (options.isNotEmpty()) HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(addLabel) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    onClick = {
                        open = false
                        onAdd()
                    },
                )
            }
        }
    }
}
