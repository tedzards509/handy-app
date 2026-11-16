package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.feature.calendar.domain.ApplyScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.toEvent
import java.time.Instant

private enum class NameTarget { NEW, RENAME }

/** Edits week templates on a Monday to Sunday grid and assigns them to weeks. */
@Composable
fun WeekTemplatesScreen(onOpenDrawer: () -> Unit) {
    val vm = appViewModel {
        WeekTemplatesViewModel(scheduleRepository, calendarRepository, ApplyScheduleTemplate(scheduleRepository, calendarRepository))
    }
    val templates by vm.templates.collectAsStateWithLifecycle()
    val template by vm.template.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf<NameTarget?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var assigning by rememberSaveable { mutableStateOf(false) }

    val days = remember { List(7) { TEMPLATE_WEEK.plusDays(it.toLong()) } }
    val events = remember(items) {
        items.map { it.toEvent(TEMPLATE_WEEK, TEMPLATE_ZONE, it.calendarId.orEmpty()).copy(id = it.id) }
    }
    fun minutes(instant: Instant) = minutesFrom(TEMPLATE_WEEK, instant, TEMPLATE_ZONE)

    ScreenScaffold(
        title = template?.name ?: stringResource(R.string.nav_week_templates),
        onOpenDrawer = onOpenDrawer,
        actions = {
            if (template != null) {
                IconButton(onClick = { assigning = true }) {
                    Icon(Icons.Outlined.EventRepeat, stringResource(R.string.assign_weeks))
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.more_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    templates.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            leadingIcon = { if (option.id == template?.id) Icon(Icons.Outlined.Check, null) },
                            onClick = {
                                menu = false
                                vm.select(option.id)
                            },
                        )
                    }
                    if (templates.isNotEmpty()) HorizontalDivider()
                    DropdownMenuItem(text = { Text(stringResource(R.string.new_template)) }, onClick = {
                        menu = false
                        naming = NameTarget.NEW
                    })
                    if (template != null) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = {
                            menu = false
                            naming = NameTarget.RENAME
                        })
                        DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = {
                            menu = false
                            confirmDelete = true
                        })
                    }
                }
            }
        },
        floatingActionButton = {
            if (template == null) {
                ExtendedFloatingActionButton(
                    text = { Text(stringResource(R.string.new_template)) },
                    icon = { Icon(Icons.Outlined.Add, null) },
                    onClick = { naming = NameTarget.NEW },
                )
            }
        },
    ) { padding ->
        if (template != null) {
            DayGrid(
                days = days,
                events = events,
                zone = TEMPLATE_ZONE,
                colorOf = rememberEventColors(calendars, categories),
                isEditable = { true },
                onEventClick = { vm.open(it.id) },
                onCreate = { start, end -> vm.openNew(minutes(start), minutes(end)) },
                onRetime = { event, start, end -> vm.retime(event.id, minutes(start), minutes(end)) },
                modifier = Modifier.padding(padding),
                showDates = false,
            )
        }
    }

    naming?.let { target ->
        NameDialog(
            title = stringResource(if (target == NameTarget.NEW) R.string.new_template else R.string.rename),
            initial = if (target == NameTarget.RENAME) template?.name.orEmpty() else "",
            onDismiss = { naming = null },
        ) { name ->
            naming = null
            if (target == NameTarget.NEW) vm.createTemplate(name) else vm.renameTemplate(name)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_named, template?.name.orEmpty())) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteTemplate()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (assigning) AssignWeeksSheet(vm, templates) { assigning = false }
    vm.editor?.let { ScheduleItemEditor(it, calendars, categories, vm) }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.name)) }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
