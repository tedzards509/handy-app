package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import java.time.LocalDate

/** Weeks are picked one by one; the selection is then assigned the current template or cleared. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignWeeksSheet(vm: WeekTemplatesViewModel, templates: List<ScheduleTemplate>, onDismiss: () -> Unit) {
    val assignments by vm.assignments.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(emptySet<LocalDate>()) }
    val names = remember(templates) { templates.associate { it.id to it.name } }
    val defaultCalendarName = stringResource(R.string.calendar_default_name)
    val haptics = rememberHaptics()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(Modifier.padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.assign_weeks), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(
                onClick = {
                    vm.clear(selected)
                    onDismiss()
                },
                enabled = selected.any { it in assignments },
            ) { Text(stringResource(R.string.clear)) }
            TextButton(
                onClick = {
                    vm.assign(selected, defaultCalendarName)
                    onDismiss()
                },
                enabled = selected.isNotEmpty(),
            ) { Text(stringResource(R.string.assign)) }
        }
        LazyColumn(state = rememberLazyListState(vm.thisWeekIndex)) {
            items(vm.weeks, key = { it.toString() }) { week ->
                val checked = week in selected
                ListItem(
                    headlineContent = {
                        Text(
                            stringResource(R.string.week_range, week.format(rememberDayMonthFormatter()), week.plusDays(6).format(rememberDateFormatter())),
                            fontWeight = if (week == vm.thisWeek) FontWeight.SemiBold else null,
                        )
                    },
                    supportingContent = assignments[week]?.let { id -> names[id]?.let { { Text(it) } } },
                    leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                    modifier = Modifier.toggleable(checked, role = Role.Checkbox) {
                        haptics.toggle(it)
                        selected = if (it) selected + week else selected - week
                    },
                )
            }
        }
    }
}
