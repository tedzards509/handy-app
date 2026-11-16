package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.di.appViewModel
import eu.edzards.handyapp.core.ui.DatePickerFor
import eu.edzards.handyapp.core.ui.ScreenScaffold
import java.time.LocalDate

@Composable
fun calendarViewModel() = appViewModel { CalendarViewModel(calendarRepository, notificationRuleRepository, eventNotifier) }

/** Shared calendar screen frame: top bar with today, date selector, search and calendar visibility; event editor. */
@Composable
fun CalendarFrame(
    vm: CalendarViewModel,
    title: String,
    onOpenDrawer: () -> Unit,
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var managing by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold(
        title = title,
        onOpenDrawer = onOpenDrawer,
        actions = {
            IconButton(onClick = { vm.date = LocalDate.now(vm.zone) }) {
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
        floatingActionButton = floatingActionButton,
        content = content,
    )

    if (picking) DatePickerFor(vm.date, { vm.date = it }, { picking = false })
    if (searching) SearchDialog(vm) { searching = false }
    if (managing) CalendarsSheet(vm) { managing = false }
    vm.editor?.let { EventEditor(it, vm) }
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
    )
}
