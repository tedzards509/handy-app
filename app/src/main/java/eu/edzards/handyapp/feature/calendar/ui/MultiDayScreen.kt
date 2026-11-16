package eu.edzards.handyapp.feature.calendar.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import eu.edzards.handyapp.core.time.weekStartOf

/** Three days from the selected date in portrait, the selected week in landscape. */
@Composable
fun MultiDayScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val count = if (landscape) 7 else 3
    val start = if (landscape) weekStartOf(vm.date) else vm.date
    val days = remember(start, count) { List(count) { start.plusDays(it.toLong()) } }
    LaunchedEffect(start, count) { vm.showRange(start, count) }
    CalendarFrame(vm, start.format(monthFormatter), onOpenDrawer) { padding ->
        CalendarDayGrid(vm, days, Modifier.padding(padding)) { vm.date = vm.date.plusDays(it.toLong() * count) }
    }
}
