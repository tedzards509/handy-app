package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs

/** Month grid; tapping a day opens its time grid below for creating and retiming events. */
@Composable
fun MonthlyScreen(onOpenDrawer: () -> Unit) {
    val vm = calendarViewModel()
    val month = YearMonth.from(vm.date)
    val gridStart = weekStartOf(month.atDay(1))
    val weeks = ((ChronoUnit.DAYS.between(gridStart, month.atEndOfMonth()) + 7) / 7).toInt()
    var dayOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(gridStart, weeks) { vm.showRange(gridStart, weeks * 7) }
    val events by vm.events.collectAsStateWithLifecycle()
    val colorOf = rememberEventColors(vm)

    CalendarFrame(vm, month.atDay(1).format(monthFormatter), onOpenDrawer) { padding ->
        Column(Modifier.padding(padding)) {
            AnimatedContent(
                targetState = month,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInHorizontally { it * direction / 5 } + fadeIn()) togetherWith fadeOut()
                },
                modifier = Modifier.weight(1f).clipToBounds(),
                label = "month",
            ) { shown ->
                MonthGrid(
                    month = shown,
                    weeks = ((ChronoUnit.DAYS.between(weekStartOf(shown.atDay(1)), shown.atEndOfMonth()) + 7) / 7).toInt(),
                    events = events,
                    zone = vm.zone,
                    selected = vm.date.takeIf { dayOpen },
                    colorOf = colorOf,
                    onDayClick = { date ->
                        if (dayOpen && date == vm.date) {
                            dayOpen = false
                        } else {
                            vm.date = date
                            dayOpen = true
                        }
                    },
                    onSwipe = { vm.date = vm.date.plusMonths(it.toLong()).withDayOfMonth(1) },
                )
            }
            AnimatedVisibility(dayOpen, enter = expandVertically(), exit = shrinkVertically()) {
                Column(Modifier.fillMaxHeight(0.55f)) {
                    HorizontalDivider()
                    CalendarDayGrid(vm, listOf(vm.date), Modifier.fillMaxSize()) { vm.date = vm.date.plusDays(it.toLong()) }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    weeks: Int,
    events: List<Event>,
    zone: ZoneId,
    selected: LocalDate?,
    colorOf: (Event) -> Color,
    onDayClick: (LocalDate) -> Unit,
    onSwipe: (Int) -> Unit,
) {
    val currentSwipe by rememberUpdatedState(onSwipe)
    val start = weekStartOf(month.atDay(1))
    val today = LocalDate.now(zone)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (abs(total) > 80.dp.toPx()) currentSwipe(if (total < 0) 1 else -1) },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    },
                )
            },
    ) {
        Row {
            (0 until 7).forEach {
                Text(
                    start.plusDays(it.toLong()).format(weekdayFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        (0 until weeks).forEach { week ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.weight(1f)) {
                (0 until 7).forEach { weekday ->
                    val date = start.plusDays(week * 7L + weekday)
                    DayCell(
                        date = date,
                        inMonth = YearMonth.from(date) == month,
                        isToday = date == today,
                        isSelected = date == selected,
                        events = events.filter { it.occursOn(date, zone) },
                        colorOf = colorOf,
                        onClick = { onDayClick(date) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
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
