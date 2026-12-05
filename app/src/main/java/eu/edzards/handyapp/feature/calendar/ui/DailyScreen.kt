package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier

@Composable
fun DailyScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    // The grid composes the neighbouring days for swiping.
    LaunchedEffect(vm.date) { vm.showRange(vm.date.minusDays(1), 3) }
    CalendarFrame(vm, vm.date.format(rememberMonthFormatter()), onOpenDrawer) { padding ->
        CalendarDayGrid(vm, listOf(vm.date), Modifier.padding(padding)) { vm.date = vm.date.plusDays(it.toLong()) }
    }
}
