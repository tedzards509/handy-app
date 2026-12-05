package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.ExpandableFab
import eu.edzards.handyapp.core.ui.FabAction
import eu.edzards.handyapp.core.ui.ScreenScaffold
import eu.edzards.handyapp.core.ui.rememberHaptics
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun calendarViewModel() = appViewModel { CalendarViewModel(calendarRepository, notificationRuleRepository, eventNotifier, clock) }

@Composable
fun reminderViewModel() = appViewModel { ReminderViewModel(reminderRepository, notificationRuleRepository, notificationScheduler, clock) }

/**
 * Shared calendar screen frame: top bar with today, date selector, search and calendar visibility; FAB adding an
 * event or a reminder on the selected date; event and reminder editors.
 */
@Composable
fun CalendarFrame(
    vm: CalendarViewModel,
    title: String,
    onOpenDrawer: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val reminders = reminderViewModel()
    var picking by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var managing by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(
        title = title,
        onOpenDrawer = onOpenDrawer,
        actions = {
            IconButton(onClick = { vm.jumpTo(LocalDate.now(vm.zone)) }) {
                Icon(Icons.Outlined.Today, stringResource(R.string.today))
            }
            IconButton(onClick = { picking = true }) {
                Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.select_date))
            }
            IconButton(onClick = { searching = true }) {
                Icon(Icons.Outlined.Search, stringResource(R.string.search_events))
            }
            IconButton(onClick = { managing = true }) {
                Icon(Icons.Outlined.Layers, stringResource(R.string.calendars))
            }
        },
        floatingActionButton = {
            ExpandableFab(
                stringResource(R.string.create),
                listOf(
                    FabAction(stringResource(R.string.fab_event), Icons.Outlined.Event) {
                        val start = vm.date.atTime(LocalTime.now(vm.zone).withMinute(0).withSecond(0).withNano(0).plusHours(1))
                        vm.openNew(start.atZone(vm.zone).toInstant(), start.plusHours(1).atZone(vm.zone).toInstant())
                    },
                    FabAction(stringResource(R.string.fab_reminder), Icons.Outlined.NotificationsActive) { reminders.openNew(vm.date) },
                ),
            )
        },
        content = content,
    )

    if (picking) DatePickerFor(vm.date, vm::jumpTo, { picking = false })
    if (searching) SearchDialog(vm) { searching = false }
    if (managing) CalendarsSheet(vm) { managing = false }
    vm.editor?.let { EventEditor(it, vm) }
    reminders.editor?.let { key(it) { ReminderEditor(it, reminders) } }
}

/** [DayGrid] bound to the shared [CalendarViewModel]. */
@Composable
fun CalendarDayGrid(
    vm: CalendarViewModel,
    days: List<LocalDate>,
    modifier: Modifier = Modifier,
    onSwipe: ((Int) -> Unit)? = null,
) {
    val events by vm.events.collectAsStateWithLifecycle()
    val reminderVm = reminderViewModel()
    val reminders by reminderVm.reminders.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    DayGrid(
        days = days,
        events = events,
        zone = vm.zone,
        colorOf = rememberEventColors(vm),
        isEditable = vm::isEditable,
        onEventClick = vm::open,
        onCreate = { start, end -> vm.openNew(start, end) },
        onRetime = vm::retime,
        modifier = modifier,
        onSwipe = onSwipe,
        reminders = reminders,
        onReminderClick = reminderVm::open,
        onReminderDone = {
            haptics.confirm()
            reminderVm.complete(it.id)
        },
    )
}
