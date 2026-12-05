package eu.edzards.handyapp.feature.calendar.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration

/** Three days from the selected date in portrait, seven in landscape; swiping snaps to single days. */
@Composable
fun MultiDayScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    val count = if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) 7 else 3
    val start = vm.date
    val days = remember(start, count) { List(count) { start.plusDays(it.toLong()) } }
    // The grid composes one page of days on each side for swiping.
    LaunchedEffect(start, count) { vm.showRange(start.minusDays(count.toLong()), 3 * count) }
    CalendarFrame(vm, start.format(rememberMonthFormatter()), onOpenDrawer) { padding ->
        CalendarDayGrid(vm, days, Modifier.padding(padding)) { vm.date = vm.date.plusDays(it.toLong()) }
    }
}
