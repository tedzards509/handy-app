package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.NameDialog
import eu.edzards.handyapp.core.ui.SubScreenScaffold
import java.time.Instant

/** Edits one week template on a Monday to Sunday grid. */
@Composable
fun WeekTemplateScreen(templateId: String, onBack: () -> Unit) {
    val vm = appViewModel(key = templateId) { WeekTemplateViewModel(templateId, scheduleRepository, calendarRepository) }
    val template by vm.template.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val calendars by vm.calendars.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val days = remember { List(7) { TEMPLATE_WEEK.plusDays(it.toLong()) } }
    val events = remember(items) { items.map { it.toDraft(isNew = false).event } }
    fun minutes(instant: Instant) = minutesFrom(TEMPLATE_WEEK, instant, TEMPLATE_ZONE)

    SubScreenScaffold(
        title = { Text(template?.name.orEmpty()) },
        onBack = onBack,
        actions = {
            IconButton(onClick = { renaming = true }, enabled = template != null) {
                Icon(Icons.Outlined.Edit, stringResource(R.string.rename))
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Outlined.Delete, stringResource(R.string.delete))
            }
        },
    ) { padding ->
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

    if (renaming) {
        NameDialog(
            title = stringResource(R.string.rename),
            initial = template?.name.orEmpty(),
            onDismiss = { renaming = false },
            onConfirm = { name ->
                renaming = false
                vm.rename(name)
            },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_named, template?.name.orEmpty()),
            onConfirm = {
                confirmDelete = false
                vm.delete()
                onBack()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    vm.editor?.let {
        EventEditor(
            draft = it,
            categories = categories,
            zone = TEMPLATE_ZONE,
            onSave = vm::save,
            onDelete = vm::deleteItem,
            onDismiss = vm::closeEditor,
            onAddCategory = vm::saveCategory,
            template = true,
        )
    }
}
