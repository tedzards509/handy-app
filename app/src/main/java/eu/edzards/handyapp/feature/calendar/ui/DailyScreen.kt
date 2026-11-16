package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier

@Composable
fun DailyScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    LaunchedEffect(vm.date) { vm.showRange(vm.date, 1) }
    CalendarFrame(vm, vm.date.format(monthFormatter), onOpenDrawer) { padding ->
        CalendarDayGrid(vm, listOf(vm.date), Modifier.padding(padding)) { vm.date = vm.date.plusDays(it.toLong()) }
    }
}
