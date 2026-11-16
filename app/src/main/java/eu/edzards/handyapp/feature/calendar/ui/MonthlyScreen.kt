package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.time.weekStartOf
import eu.edzards.handyapp.feature.calendar.domain.Event
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private const val VISIBLE_WEEKS = 6
private val firstWeek = weekStartOf(LocalDate.of(1900, 1, 1))
private const val WEEK_COUNT = 400 * 53

private fun weekIndex(date: LocalDate) = ChronoUnit.WEEKS.between(firstWeek, weekStartOf(date)).toInt()
private fun weekAt(index: Int): LocalDate = firstWeek.plusWeeks(index.toLong())

/** Month of the six weeks shown from [firstIndex]: the one holding their middle. */
private fun shownMonth(firstIndex: Int): YearMonth = YearMonth.from(weekAt(firstIndex + 2).plusDays(3))

/**
 * Weeks scrolling vertically and snapping to whole weeks, six to a screen; tapping a day opens its time grid below
 * for creating and retiming events.
 */
@Composable
fun MonthlyScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    val listState = rememberLazyListState(weekIndex(YearMonth.from(vm.date).atDay(1)))
    val month by remember { derivedStateOf { shownMonth(listState.firstVisibleItemIndex) } }
    CalendarFrame(vm, month.atDay(1).format(monthFormatter), onOpenDrawer) { padding ->
        MonthView(vm, listState, Modifier.padding(padding))
    }
}

@Composable
internal fun MonthView(vm: CalendarViewModel, listState: LazyListState, modifier: Modifier = Modifier) {
    var dayOpen by rememberSaveable { mutableStateOf(false) }
    val month by remember { derivedStateOf { shownMonth(listState.firstVisibleItemIndex) } }
    val events by vm.events.collectAsStateWithLifecycle()
    val colorOf = rememberEventColors(vm)
    val today = LocalDate.now(vm.zone)

    // Loads whole blocks of weeks around the visible ones, so scrolling within a block does not query again.
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex / VISIBLE_WEEKS }.collect { block ->
            vm.showRange(weekAt((block - 1) * VISIBLE_WEEKS), 4 * VISIBLE_WEEKS * 7)
        }
    }
    // Today, the date picker and day swipes may select a date outside the shown weeks.
    LaunchedEffect(vm.date, vm.jumps) {
        val index = weekIndex(vm.date)
        val first = listState.firstVisibleItemIndex
        if (index !in first until first + VISIBLE_WEEKS) listState.scrollToItem(weekIndex(YearMonth.from(vm.date).atDay(1)))
    }

    Column(modifier) {
        WeekdayHeader(weekAt(0))
        BoxWithConstraints(Modifier.weight(1f)) {
            val rowHeight = maxHeight / VISIBLE_WEEKS
            LazyColumn(state = listState, flingBehavior = rememberSnapFlingBehavior(listState)) {
                items(WEEK_COUNT, key = { it }) { index ->
                    val start = weekAt(index)
                    Column(Modifier.height(rowHeight)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.weight(1f)) {
                            (0 until 7).forEach { weekday ->
                                val date = start.plusDays(weekday.toLong())
                                DayCell(
                                    date = date,
                                    inMonth = YearMonth.from(date) == month,
                                    isToday = date == today,
                                    isSelected = dayOpen && date == vm.date,
                                    events = events.filter { it.occursOn(date, vm.zone) },
                                    colorOf = colorOf,
                                    onClick = {
                                        if (dayOpen && date == vm.date) {
                                            dayOpen = false
                                        } else {
                                            vm.date = date
                                            dayOpen = true
                                        }
                                    },
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(dayOpen, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.fillMaxHeight(0.55f)) {
                HorizontalDivider()
                CalendarDayGrid(vm, listOf(vm.date), Modifier.fillMaxSize()) { vm.date = vm.date.plusDays(it.toLong()) }
            }
        }
    }
}

@Composable
private fun WeekdayHeader(weekStart: LocalDate) {
    Row {
        (0 until 7).forEach {
            Text(
                weekStart.plusDays(it.toLong()).format(weekdayFormatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    events: List<Event>,
    colorOf: (Event) -> Color,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .then(if (isSelected) Modifier.border(2.dp, colors.primary, RoundedCornerShape(6.dp)) else Modifier)
            .clickable(onClick = onClick)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .background(if (isToday) colors.primary else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    isToday -> colors.onPrimary
                    inMonth -> colors.onSurface
                    else -> colors.onSurfaceVariant.copy(alpha = 0.6f)
                },
            )
        }
        events.take(3).forEach { event ->
            val (color, content) = eventFill(event, colorOf(event))
            Text(
                event.title,
                style = MaterialTheme.typography.labelSmall,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .fillMaxWidth()
                    .background(color, RoundedCornerShape(3.dp))
                    .slotRibbon(event, content, 6.dp)
                    .padding(horizontal = 2.dp),
            )
        }
        if (events.size > 3) {
            Text(
                stringResource(R.string.more_events, events.size - 3),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
