package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.ConfirmDialog
import eu.edzards.handyapp.core.ui.PlainTextField
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.feature.calendar.domain.ApplyScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun weeksViewModel() = appViewModel {
    WeeksViewModel(
        scheduleRepository,
        calendarRepository,
        ApplyScheduleTemplate(scheduleRepository, calendarRepository, notificationRuleRepository, eventNotifier),
        clock,
    )
}

/** Weeks around the current one, each with its template picker and note. */
@Composable
fun WeeksScreen(onOpenDrawer: () -> Unit, onOpenTemplates: () -> Unit) {
    val vm = weeksViewModel()
    val templates by vm.templates.collectAsStateWithLifecycle()
    val assignments by vm.assignments.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val defaultCalendarName = stringResource(R.string.calendar_default_name)
    val listState = rememberLazyListState(vm.thisWeekIndex)
    val scope = rememberCoroutineScope()

    ScreenScaffold(
        title = stringResource(R.string.nav_weeks),
        onOpenDrawer = onOpenDrawer,
        actions = {
            IconButton(onClick = { scope.launch { listState.animateScrollToItem(vm.thisWeekIndex) } }) {
                Icon(Icons.Outlined.Today, stringResource(R.string.this_week))
            }
            IconButton(onClick = onOpenTemplates) {
                Icon(Icons.Outlined.EditCalendar, stringResource(R.string.week_templates))
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp, 8.dp),
            modifier = Modifier.padding(padding),
        ) {
            items(vm.weeks, key = { it.toString() }) { week ->
                WeekCard(
                    week = week,
                    isCurrent = week == vm.thisWeek,
                    templates = templates,
                    templateId = assignments[week],
                    note = notes[week].orEmpty(),
                    onApply = { id -> if (id == null) vm.clear(setOf(week)) else vm.assign(id, setOf(week), defaultCalendarName) },
                    onNote = { vm.saveNote(week, it) },
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * One week: date range, template picker and note. Picking while a template is applied asks first, because its
 * copied events are replaced including edited ones. [onApply] gets null to clear.
 */
@Composable
fun WeekCard(
    week: LocalDate,
    isCurrent: Boolean,
    templates: List<ScheduleTemplate>,
    templateId: String?,
    note: String,
    onApply: (String?) -> Unit,
    onNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current = templates.firstOrNull { it.id == templateId }
    var pending by remember { mutableStateOf<String?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var editedNote by remember(week) { mutableStateOf<String?>(null) }
    val noTemplate = stringResource(R.string.no_template)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = if (isCurrent) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else CardDefaults.cardColors(),
    ) {
        Text(
            weekRangeText(week),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isCurrent) FontWeight.SemiBold else null,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        MenuRow(
            icon = Icons.Outlined.EventRepeat,
            label = stringResource(R.string.week_template),
            text = current?.name ?: noTemplate,
            color = null,
            enabled = true,
            options = listOf(Triple(null, noTemplate, null)) + templates.map { Triple(it.id, it.name, null) },
            onPick = { id: String? ->
                when {
                    current != null -> {
                        pending = id
                        confirming = true
                    }
                    id != null -> onApply(id)
                }
            },
        )
        FormRow(Icons.AutoMirrored.Outlined.Notes, Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
            PlainTextField(
                value = editedNote ?: note,
                onValueChange = {
                    editedNote = it
                    onNote(it)
                },
                placeholder = stringResource(R.string.week_note),
                singleLine = false,
            )
        }
    }

    if (confirming && current != null) {
        val replacing = pending != null
        ConfirmDialog(
            title = stringResource(if (replacing) R.string.replace_week_template else R.string.remove_week_template, current.name),
            text = stringResource(R.string.week_events_replaced),
            confirmLabel = stringResource(if (replacing) R.string.replace else R.string.remove),
            onConfirm = {
                confirming = false
                onApply(pending)
            },
            onDismiss = { confirming = false },
        )
    }
}
