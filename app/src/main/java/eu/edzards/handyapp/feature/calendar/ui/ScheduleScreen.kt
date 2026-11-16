package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Event
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

private const val PAGE_DAYS = 60
private const val MAX_DAYS = 730

/** Agenda list of days with events, starting at the selected date and growing while scrolling. */
@Composable
fun ScheduleScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    var days by rememberSaveable { mutableIntStateOf(PAGE_DAYS) }
    LaunchedEffect(vm.date, days) { vm.showRange(vm.date, days) }
    val events by vm.events.collectAsStateWithLifecycle()
    val colorOf = rememberEventColors(vm)
    val today = LocalDate.now(vm.zone)
    val byDay = remember(events, vm.date, days) {
        val end = vm.date.plusDays(days.toLong())
        val map = sortedMapOf<LocalDate, MutableList<Event>>()
        events.forEach { event ->
            var date = maxOf(event.start.atZone(vm.zone).toLocalDate(), vm.date)
            while (date < end && event.occursOn(date, vm.zone)) {
                map.getOrPut(date) { mutableListOf() } += event
                date = date.plusDays(1)
            }
        }
        map.toList()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(vm.date) { listState.scrollToItem(0) }
    val nearEnd by remember {
        derivedStateOf { (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= listState.layoutInfo.totalItemsCount - 3 }
    }
    LaunchedEffect(nearEnd, days) { if (nearEnd && days < MAX_DAYS) days += PAGE_DAYS }

    CalendarFrame(
        vm = vm,
        title = vm.date.format(monthFormatter),
        onOpenDrawer = onOpenDrawer,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val start = vm.date.atTime(LocalTime.now(vm.zone).withMinute(0).withSecond(0).withNano(0).plusHours(1))
                    vm.openNew(start.atZone(vm.zone).toInstant(), start.plusHours(1).atZone(vm.zone).toInstant())
                },
            ) { Icon(Icons.Outlined.Add, stringResource(R.string.new_event)) }
        },
    ) { padding ->
        LazyColumn(state = listState, contentPadding = padding) {
            byDay.forEachIndexed { index, (date, dayEvents) ->
                val month = YearMonth.from(date)
                if (index == 0 || YearMonth.from(byDay[index - 1].first) != month) {
                    item(key = "m$month") {
                        Text(
                            month.atDay(1).format(monthFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 72.dp, top = 20.dp, bottom = 8.dp),
                        )
                    }
                }
                item(key = date.toString()) {
                    AgendaDay(date, date == today, dayEvents, vm.zone, colorOf, vm::open, Modifier.animateItem())
                }
            }
        }
    }
}

@Composable
private fun AgendaDay(
    date: LocalDate,
    isToday: Boolean,
    events: List<Event>,
    zone: ZoneId,
    colorOf: (Event) -> Color,
    onClick: (Event) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(Modifier.width(56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                date.format(weekdayFormatter),
                style = MaterialTheme.typography.labelSmall,
                color = if (isToday) colors.primary else colors.onSurfaceVariant,
            )
            Box(
                Modifier.size(36.dp).background(if (isToday) colors.primary else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isToday) colors.onPrimary else colors.onSurface,
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            events.forEach { event ->
                val color = colorOf(event)
                val content = contentColorFor(color)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(color)
                        .clickable { onClick(event) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        event.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(eventTimeText(event, zone), style = MaterialTheme.typography.bodySmall, color = content)
                }
            }
        }
    }
}
