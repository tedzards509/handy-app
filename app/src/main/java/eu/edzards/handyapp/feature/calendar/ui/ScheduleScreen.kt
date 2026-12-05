package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import java.time.Instant
import java.time.LocalDate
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
    val reminderVm = reminderViewModel()
    val reminders by reminderVm.reminders.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val colorOf = rememberEventColors(vm)
    val now = currentDateTime(vm.zone)
    val today = now.toLocalDate()
    val byDay = remember(events, reminders, vm.date, days, today) { agendaDays(events, reminders, vm.date, days, today, vm.zone) }
    val listState = rememberLazyListState()
    LaunchedEffect(vm.date, vm.jumps) { listState.scrollToItem(0) }
    val nearEnd by remember {
        derivedStateOf { (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= listState.layoutInfo.totalItemsCount - 3 }
    }
    LaunchedEffect(nearEnd, days) { if (nearEnd && days < MAX_DAYS) days += PAGE_DAYS }

    CalendarFrame(vm = vm, title = vm.date.format(monthFormatter), onOpenDrawer = onOpenDrawer) { padding ->
        LazyColumn(state = listState, contentPadding = padding) {
            byDay.forEachIndexed { index, day ->
                val date = day.date
                val month = YearMonth.from(date)
                if (index == 0 || YearMonth.from(byDay[index - 1].date) != month) {
                    item(key = "m$month") {
                        Text(
                            month.atDay(1).format(monthFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(start = 72.dp, top = 20.dp, bottom = 8.dp),
                        )
                    }
                }
                item(key = date.toString()) {
                    AgendaDay(
                        day = day,
                        isToday = date == today,
                        now = now.atZone(vm.zone).toInstant(),
                        zone = vm.zone,
                        colorOf = colorOf,
                        onClick = vm::open,
                        onReminderClick = reminderVm::open,
                        onReminderDone = { haptics.confirm(); reminderVm.complete(it.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

/** One agenda row: the events covering [date] and the open reminders due on it. */
data class AgendaDayItems(val date: LocalDate, val events: List<Event>, val reminders: List<Reminder>)

/** Days from [from] on with events or reminders; overdue reminders are listed today, so only when today is shown. */
fun agendaDays(events: List<Event>, reminders: List<Reminder>, from: LocalDate, days: Int, today: LocalDate, zone: ZoneId): List<AgendaDayItems> {
    val end = from.plusDays(days.toLong())
    val byEvents = mutableMapOf<LocalDate, MutableList<Event>>()
    events.forEach { event ->
        var date = maxOf(event.start.atZone(zone).toLocalDate(), from)
        while (date < end && event.occursOn(date, zone)) {
            byEvents.getOrPut(date) { mutableListOf() } += event
            date = date.plusDays(1)
        }
    }
    val byReminders = reminders.groupBy { maxOf(it.nextDueAt.atZone(zone).toLocalDate(), today) }.filterKeys { it >= from && it < end }
    return (byEvents.keys + byReminders.keys).sorted()
        .map { AgendaDayItems(it, byEvents[it].orEmpty(), byReminders[it].orEmpty().sortedBy(Reminder::nextDueAt)) }
}

@Composable
private fun AgendaDay(
    day: AgendaDayItems,
    isToday: Boolean,
    now: Instant,
    zone: ZoneId,
    colorOf: (Event) -> Color,
    onClick: (Event) -> Unit,
    onReminderClick: (Reminder) -> Unit,
    onReminderDone: (Reminder) -> Unit,
    modifier: Modifier,
) {
    val (date, events, reminders) = day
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
            reminders.forEach { reminder ->
                ReminderRow(reminder, overdue = reminder.nextDueAt < now, zone, { onReminderClick(reminder) }, { onReminderDone(reminder) })
            }
            events.forEach { event ->
                val (color, content) = eventFill(event, colorOf(event))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onClick(event) }
                        .eventBackground(event, color, RoundedCornerShape(8.dp), 8.dp)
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
                    if (event.location.isNotBlank()) {
                        Text(event.location, style = MaterialTheme.typography.bodySmall, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(reminder: Reminder, overdue: Boolean, zone: ZoneId, onClick: () -> Unit, onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(
            reminder.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 12.dp),
        )
        Text(
            reminder.nextDueAt.atZone(zone).format(if (overdue) dateTimeFormatter else timeFormatter),
            style = MaterialTheme.typography.bodySmall,
            color = if (overdue) colors.error else colors.onSurfaceVariant,
        )
        IconButton(onClick = onDone) { Icon(Icons.Outlined.Check, stringResource(R.string.reminder_done)) }
    }
}
