package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.core.ui.rememberHaptics
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.DragMode
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.MINUTES_PER_DAY
import eu.edzards.handyapp.feature.calendar.domain.dragged
import eu.edzards.handyapp.feature.calendar.domain.layoutOverlaps
import eu.edzards.handyapp.feature.calendar.domain.minutesToPx
import eu.edzards.handyapp.feature.calendar.domain.pxToMinutes
import eu.edzards.handyapp.feature.calendar.domain.snapDays
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

private const val SNAP_MINUTES = 15
internal const val MIN_VISUAL_MINUTES = 20
private const val MIN_HOUR_DP = 24f
private const val MAX_HOUR_DP = 240f
private const val DEFAULT_HOUR_DP = 56f
internal val TimeColumnWidth = 48.dp

private data class GridDraft(val span: GridSpan, val event: Event?)

/**
 * Time grid for consecutive [days] with vertical pinch zoom, overlap layout, tap-to-create outline,
 * long-press retiming and horizontal swipe. With [onSwipe], `days.size` days on each side are composed off screen so
 * they slide in during the swipe; the release snaps to whole days and [onSwipe] gets the days moved (negative: back).
 * Load events for that wider range. [reminders] are drawn as compact markers at their due time. [clock] gives today
 * and the current-time line.
 */
@Composable
fun DayGrid(
    days: List<LocalDate>,
    events: List<Event>,
    zone: ZoneId,
    colorOf: (Event) -> Color,
    isEditable: (Event) -> Boolean,
    onEventClick: (Event) -> Unit,
    onCreate: (start: Instant, end: Instant) -> Unit,
    onRetime: (event: Event, start: Instant, end: Instant) -> Unit,
    modifier: Modifier = Modifier,
    onSwipe: ((Int) -> Unit)? = null,
    showDates: Boolean = true,
    reminders: List<Reminder> = emptyList(),
    onReminderClick: (Reminder) -> Unit = {},
    onReminderDone: (Reminder) -> Unit = {},
    clock: Clock = Clock.system(zone),
) {
    val buffer = if (onSwipe != null) days.size else 0
    val rendered = remember(days.first(), days.size, buffer) { List(days.size + 2 * buffer) { days.first().plusDays((it - buffer).toLong()) } }
    val origin = rendered.first()
    val density = LocalDensity.current
    val haptics = rememberHaptics()

    var hourDp by rememberSaveable { mutableFloatStateOf(DEFAULT_HOUR_DP) }
    var scrollY by rememberSaveable { mutableFloatStateOf(-1f) }
    var viewport by remember { mutableIntStateOf(0) }
    var viewportWidth by remember { mutableIntStateOf(0) }
    var swipeOffset by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    var draft by remember(origin, days.size) { mutableStateOf<GridDraft?>(null) }
    val hourPx = hourDp * density.density
    val timeColumnPx = with(density) { TimeColumnWidth.toPx() }
    fun columnWidth() = (viewportWidth - timeColumnPx) / days.size
    val stripOffset = { swipeOffset - buffer * columnWidth() }
    fun maxScroll() = (24 * hourDp * density.density - viewport).coerceAtLeast(0f)
    fun instant(minutes: Int) = gridInstant(origin, minutes, zone)
    fun setDraft(span: GridSpan, event: Event?) {
        if (draft != null && draft?.span != span) haptics.tick()
        draft = GridDraft(span, event)
    }

    val now = currentDateTime(clock)
    LaunchedEffect(viewport) {
        if (viewport > 0 && scrollY < 0) {
            val hour = if (now.toLocalDate() in days) now.hour - 1 else 7
            scrollY = (hour.coerceAtLeast(0) * hourPx).coerceAtMost(maxScroll())
        }
    }

    val timed = remember(events) { events.filter { !it.allDay } }
    val allDay = remember(events) { events.filter { it.allDay } }
    val placed = remember(timed, origin, rendered.size, zone) {
        rendered.indices.flatMap { day ->
            val segments = timed.mapNotNull { e -> e.gridSpan(origin, zone).segmentOn(day)?.let { e to it } }
            val layout = layoutOverlaps(
                segments.associate { (e, s) -> e.id to s.copy(end = maxOf(s.end, s.start + MIN_VISUAL_MINUTES)) },
            )
            segments.map { (e, s) -> PlacedEvent(e, day, s, layout.getValue(e.id)) }
        }.sortedBy { it.placement.depth }
    }

    Column(modifier) {
        Row(Modifier.padding(start = TimeColumnWidth).clipToBounds()) {
            Row(Modifier.strip(rendered.size, days.size, stripOffset)) {
                rendered.forEach { DayHeader(it, it == now.toLocalDate(), showDates, Modifier.weight(1f)) }
            }
        }
        if (allDay.isNotEmpty()) {
            Row(Modifier.padding(start = TimeColumnWidth, top = 2.dp, bottom = 2.dp).clipToBounds()) {
                Row(Modifier.strip(rendered.size, days.size, stripOffset)) {
                    rendered.forEach { day ->
                        AllDayCell(allDay.filter { it.occursOn(day, zone) }, colorOf, onEventClick, Modifier.weight(1f))
                    }
                }
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .onSizeChanged {
                    viewport = it.height
                    viewportWidth = it.width
                    // the viewport grows when the all-day row disappears; keep the grid bottom anchored
                    if (scrollY > maxScroll()) scrollY = maxScroll()
                }
                .verticalPinch { factor, focusY ->
                    val oldPx = hourDp * density.density
                    hourDp = (hourDp * factor).coerceIn(MIN_HOUR_DP, MAX_HOUR_DP)
                    val newPx = hourDp * density.density
                    scrollY = ((scrollY + focusY) * newPx / oldPx - focusY).coerceIn(0f, maxScroll())
                }
                .scrollable(
                    rememberScrollableState { delta ->
                        val old = scrollY
                        scrollY = (scrollY - delta).coerceIn(0f, maxScroll())
                        old - scrollY
                    },
                    Orientation.Vertical,
                )
                .draggable(
                    rememberDraggableState {
                        val limit = buffer * columnWidth()
                        swipeOffset = (swipeOffset + it).coerceIn(-limit, limit)
                    },
                    Orientation.Horizontal,
                    enabled = onSwipe != null,
                    onDragStarted = { settle.stop() },
                    onDragStopped = { velocity ->
                        val column = columnWidth()
                        val moved = snapDays(swipeOffset, velocity, column, buffer)
                        settle.snapTo(swipeOffset)
                        // a new drag stops this animation, which cancels the rest of this block
                        settle.animateTo(-moved * column, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), velocity) {
                            swipeOffset = value
                        }
                        if (moved != 0) {
                            // Same frame as the date change: the shifted days land exactly where the strip stopped.
                            swipeOffset = 0f
                            onSwipe?.invoke(moved)
                        }
                    },
                ),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(Alignment.Top, unbounded = true)
                    .offset { IntOffset(0, -scrollY.coerceAtLeast(0f).roundToInt()) }
                    .height((24 * hourDp).dp),
            ) {
                TimeLabels(hourDp)
                val lineColor = MaterialTheme.colorScheme.outlineVariant
                Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxHeight()
                            .strip(rendered.size, days.size, stripOffset)
                            .drawBehind {
                                for (h in 1 until 24) {
                                    val y = h * hourPx
                                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), 1f)
                                }
                                for (d in 0 until rendered.size) {
                                    val x = d * size.width / rendered.size
                                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                                }
                            },
                    ) {
                        val columnPx = constraints.maxWidth / rendered.size.toFloat()
                        val dayShiftBounds = buffer until buffer + days.size
                        fun GridSpan.dragged(mode: DragMode, total: Offset) =
                            dragged(mode, pxToMinutes(total.y, hourPx), (total.x / columnPx).roundToInt(), SNAP_MINUTES, dayShiftBounds)

                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(origin, days.size, columnPx) {
                                    detectTapGestures { offset ->
                                        if (draft != null) {
                                            draft = null
                                            return@detectTapGestures
                                        }
                                        val day = (offset.x / columnPx).toInt().coerceIn(dayShiftBounds)
                                        val minute = (pxToMinutes(offset.y, hourDp * density.density).toInt() / 30 * 30)
                                            .coerceIn(0, MINUTES_PER_DAY - 60)
                                        val start = day * MINUTES_PER_DAY + minute
                                        haptics.tick()
                                        draft = GridDraft(GridSpan(start, start + 60), null)
                                    }
                                },
                        )

                        placed.forEach { item ->
                            key(item.event.id, item.day) {
                                val editable = isEditable(item.event)
                                EventBlock(
                                    item = item,
                                    color = colorOf(item.event),
                                    zone = zone,
                                    dimmed = draft?.event?.id == item.event.id,
                                    columnPx = columnPx,
                                    hourPx = hourPx,
                                    onTap = {
                                        draft = null
                                        onEventClick(item.event)
                                    },
                                    onLongPress = if (!editable) null else {
                                        {
                                            haptics.longPress()
                                            draft = GridDraft(item.event.gridSpan(origin, zone), item.event)
                                        }
                                    },
                                    onDrag = { total ->
                                        val base = item.event.gridSpan(origin, zone)
                                        setDraft(base.dragged(DragMode.MOVE, total), item.event)
                                    },
                                    onRelease = { moved ->
                                        val span = draft?.span
                                        if (moved && span != null) {
                                            draft = null
                                            onRetime(item.event, instant(span.start), instant(span.end))
                                        }
                                    },
                                )
                            }
                        }

                        reminders.forEach { reminder ->
                            val minutes = minutesFrom(origin, reminder.nextDueAt, zone)
                            val day = Math.floorDiv(minutes, MINUTES_PER_DAY)
                            if (day in rendered.indices) {
                                key("r" + reminder.id) {
                                    ReminderMarker(
                                        title = reminder.title,
                                        x = day * columnPx,
                                        y = minutesToPx((minutes - day * MINUTES_PER_DAY).toFloat(), hourPx),
                                        width = columnPx,
                                        onClick = { onReminderClick(reminder) },
                                        onDone = { onReminderDone(reminder) },
                                    )
                                }
                            }
                        }

                        val today = rendered.indexOf(now.toLocalDate())
                        if (today >= 0) {
                            val y = minutesToPx(now.hour * 60f + now.minute, hourPx)
                            val nowColor = MaterialTheme.colorScheme.error
                            Box(
                                Modifier
                                    .zIndex(10f)
                                    .offset { IntOffset((today * columnPx).roundToInt(), (y - 1.dp.toPx()).roundToInt()) }
                                    .width(with(density) { columnPx.toDp() })
                                    .height(2.dp)
                                    .background(nowColor),
                            )
                        }

                        draft?.let { current ->
                            val segments = rendered.indices.mapNotNull { day -> current.span.segmentOn(day)?.let { day to it } }
                            segments.forEachIndexed { index, (day, segment) ->
                                key(index) {
                                    DraftOutline(
                                        day = day,
                                        segment = segment,
                                        color = current.event?.let(colorOf) ?: MaterialTheme.colorScheme.primary,
                                        title = current.event?.title.orEmpty(),
                                        timeText = timeRangeText(instant(current.span.start).atZone(zone), instant(current.span.end).atZone(zone)),
                                        showTopHandle = index == 0,
                                        showBottomHandle = index == segments.lastIndex,
                                        columnPx = columnPx,
                                        hourPx = hourPx,
                                        onTap = {
                                            draft = null
                                            current.event?.let(onEventClick)
                                                ?: onCreate(instant(current.span.start), instant(current.span.end))
                                        },
                                        onDragStart = { draft?.span },
                                        onDrag = { mode, base, total -> setDraft(base.dragged(mode, total), draft?.event) },
                                        onDragEnd = {
                                            val d = draft
                                            val event = d?.event
                                            if (d != null && event != null && d.span != event.gridSpan(origin, zone)) {
                                                val moved = event.copy(start = instant(d.span.start), end = instant(d.span.end))
                                                draft = d.copy(event = moved)
                                                onRetime(event, moved.start, moved.end)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
