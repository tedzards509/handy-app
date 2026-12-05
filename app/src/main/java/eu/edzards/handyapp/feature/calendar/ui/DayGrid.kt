package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import eu.edzards.handyapp.R
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.GridSpan
import eu.edzards.handyapp.feature.calendar.domain.MINUTES_PER_DAY
import eu.edzards.handyapp.feature.calendar.domain.Placement
import eu.edzards.handyapp.feature.calendar.domain.layoutOverlaps
import eu.edzards.handyapp.feature.calendar.domain.minutesToPx
import eu.edzards.handyapp.feature.calendar.domain.pxToMinutes
import eu.edzards.handyapp.feature.calendar.domain.snapDays
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SNAP_MINUTES = 15
private const val MIN_VISUAL_MINUTES = 20
private const val MIN_HOUR_DP = 24f
private const val MAX_HOUR_DP = 240f
private const val DEFAULT_HOUR_DP = 56f
private val TimeColumnWidth = 48.dp
private val HandleTouch = 14.dp

private data class GridDraft(val span: GridSpan, val event: Event?)

private enum class DragMode { START, END, MOVE }

private data class PlacedEvent(val event: Event, val day: Int, val segment: GridSpan, val placement: Placement)

/**
 * Time grid for consecutive [days] with vertical pinch zoom, overlap layout, tap-to-create outline,
 * long-press retiming and horizontal swipe. With [onSwipe], `days.size` days on each side are composed off screen so
 * they slide in during the swipe; the release snaps to whole days and [onSwipe] gets the days moved (negative: back).
 * Load events for that wider range. [reminders] are drawn as compact markers at their due time.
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
) {
    val buffer = if (onSwipe != null) days.size else 0
    val rendered = remember(days.first(), days.size, buffer) { List(days.size + 2 * buffer) { days.first().plusDays((it - buffer).toLong()) } }
    val origin = rendered.first()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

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
        if (draft != null && draft?.span != span) haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        draft = GridDraft(span, event)
    }

    val now by produceState(LocalDateTime.now(zone)) {
        while (true) {
            delay(30_000)
            value = LocalDateTime.now(zone)
        }
    }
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
                        fun shiftDays(span: GridSpan, dx: Float): GridSpan {
                            val startDay = Math.floorDiv(span.start, MINUTES_PER_DAY)
                            val target = (startDay + (dx / columnPx).roundToInt()).coerceIn(dayShiftBounds)
                            val shift = (target - startDay) * MINUTES_PER_DAY
                            return GridSpan(span.start + shift, span.end + shift)
                        }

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
                                        haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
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
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draft = GridDraft(item.event.gridSpan(origin, zone), item.event)
                                        }
                                    },
                                    onDrag = { total ->
                                        val base = item.event.gridSpan(origin, zone)
                                        setDraft(shiftDays(base.moved(pxToMinutes(total.y, hourPx), SNAP_MINUTES), total.x), item.event)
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
                                        onDrag = { mode, base, total ->
                                            val dm = pxToMinutes(total.y, hourPx)
                                            val span = when (mode) {
                                                DragMode.START -> base.withStartMovedBy(dm, SNAP_MINUTES)
                                                DragMode.END -> base.withEndMovedBy(dm, SNAP_MINUTES)
                                                DragMode.MOVE -> shiftDays(base.moved(dm, SNAP_MINUTES), total.x)
                                            }
                                            setDraft(span, draft?.event)
                                        },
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

/** [visible] of [count] equal columns fill the width; the rest overflow, shifted horizontally by [offset] px. */
private fun Modifier.strip(count: Int, visible: Int, offset: () -> Float) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val stripWidth = width * count / visible
    val placeable = measurable.measure(constraints.copy(minWidth = stripWidth, maxWidth = stripWidth))
    layout(width, placeable.height) { placeable.place(offset().roundToInt(), 0) }
}

/** Intercepts two-finger gestures before children and scrolling see them; reports vertical span changes. */
private fun Modifier.verticalPinch(onZoom: (factor: Float, focusY: Float) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                val (a, b) = pressed
                val previous = abs(a.previousPosition.y - b.previousPosition.y)
                val current = abs(a.position.y - b.position.y)
                if (previous > 24f) onZoom(current / previous, (a.position.y + b.position.y) / 2)
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

@Composable
private fun DayHeader(date: LocalDate, isToday: Boolean, showDate: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            date.format(weekdayFormatter),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
        )
        if (showDate) Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (isToday) colors.primary else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = if (isToday) colors.onPrimary else colors.onSurface,
            )
        }
    }
}

@Composable
private fun AllDayCell(events: List<Event>, colorOf: (Event) -> Color, onClick: (Event) -> Unit, modifier: Modifier) {
    Column(modifier.padding(horizontal = 1.dp)) {
        events.take(3).forEach { event ->
            val color = colorOf(event)
            Text(
                event.title,
                style = MaterialTheme.typography.labelSmall,
                color = contentColorFor(color),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(bottom = 1.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onClick(event) }
                    .eventBackground(event, color, RoundedCornerShape(4.dp), 4.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
        if (events.size > 3) {
            Text(
                stringResource(R.string.more_events, events.size - 3),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun TimeLabels(hourDp: Float) {
    val formatter = hourFormatter
    Box(Modifier.width(TimeColumnWidth).fillMaxHeight()) {
        for (h in 1 until 24) {
            Text(
                LocalTime.of(h, 0).format(formatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (h * hourDp).dp - 8.dp)
                    .padding(end = 6.dp),
            )
        }
    }
}

@Composable
private fun EventBlock(
    item: PlacedEvent,
    color: Color,
    zone: ZoneId,
    dimmed: Boolean,
    columnPx: Float,
    hourPx: Float,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    onDrag: (total: Offset) -> Unit,
    onRelease: (moved: Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val currentTap by rememberUpdatedState(onTap)
    val currentLongPress by rememberUpdatedState(onLongPress)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentRelease by rememberUpdatedState(onRelease)
    val (event, day, segment, placement) = item
    val height = minutesToPx(maxOf(segment.duration, MIN_VISUAL_MINUTES).toFloat(), hourPx)
    val (background, content) = eventFill(event, color)
    Box(
        Modifier
            .zIndex(placement.depth.toFloat())
            .offset {
                IntOffset(
                    ((day + placement.left) * columnPx).roundToInt(),
                    minutesToPx(segment.start.toFloat(), hourPx).roundToInt(),
                )
            }
            .size(with(density) { (placement.width * columnPx).toDp() - 1.dp }, with(density) { height.toDp() - 1.dp })
            .graphicsLayer { alpha = if (dimmed) 0.35f else 1f }
            .clip(RoundedCornerShape(4.dp))
            .then(if (placement.depth > 0) Modifier.border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp)) else Modifier)
            .pointerInput(event.id) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var cancelled = false
                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation().also { if (it == null) cancelled = true }
                    }
                    val longPress = currentLongPress
                    when {
                        up != null -> {
                            up.consume()
                            currentTap()
                        }
                        cancelled -> Unit
                        longPress == null -> waitForUpOrCancellation()?.consume()
                        else -> {
                            longPress()
                            var total = Offset.Zero
                            var moved = false
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                total += change.positionChange()
                                change.consume()
                                if (!moved && total.getDistance() > viewConfiguration.touchSlop) moved = true
                                if (moved) currentDrag(total)
                            }
                            currentRelease(moved)
                        }
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                onClick {
                    currentTap()
                    true
                }
            }
            .eventBackground(event, background, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Column {
            Text(
                event.title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = content,
                maxLines = if (segment.duration < 45) 1 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (segment.duration >= 45) {
                Text(
                    eventTimeText(event, zone),
                    style = MaterialTheme.typography.labelSmall,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Compact reminder at its due time, top edge on [y]: tap edits, the check completes it. */
@Composable
private fun ReminderMarker(title: String, x: Float, y: Float, width: Float, onClick: () -> Unit, onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .zIndex(5f)
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .width(with(LocalDensity.current) { width.toDp() } - 1.dp)
            .height(20.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outline, shape)
            .clickable(onClick = onClick)
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
        )
        Icon(
            Icons.Outlined.Check,
            contentDescription = stringResource(R.string.reminder_done),
            tint = colors.primary,
            modifier = Modifier.fillMaxHeight().clickable(onClick = onDone).padding(horizontal = 4.dp).size(14.dp),
        )
    }
}

@Composable
private fun DraftOutline(
    day: Int,
    segment: GridSpan,
    color: Color,
    title: String,
    timeText: String,
    showTopHandle: Boolean,
    showBottomHandle: Boolean,
    columnPx: Float,
    hourPx: Float,
    onTap: () -> Unit,
    onDragStart: () -> GridSpan?,
    onDrag: (DragMode, base: GridSpan, total: Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val currentTap by rememberUpdatedState(onTap)
    val currentStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentEnd by rememberUpdatedState(onDragEnd)
    val handles by rememberUpdatedState(showTopHandle to showBottomHandle)
    val appear = remember { Animatable(0.6f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(150)) }
    val touchPx = with(density) { HandleTouch.toPx() }
    val heightPx = minutesToPx(segment.duration.toFloat(), hourPx)
    val surface = MaterialTheme.colorScheme.surface

    Box(
        Modifier
            .zIndex(20f)
            .offset {
                IntOffset((day * columnPx).roundToInt(), (minutesToPx(segment.start.toFloat(), hourPx) - touchPx).roundToInt())
            }
            .size(with(density) { columnPx.toDp() }, with(density) { (heightPx + 2 * touchPx).toDp() })
            .graphicsLayer {
                alpha = appear.value
                scaleX = 0.96f + 0.04f * appear.value
            }
            .pointerInput(Unit) { detectTapGestures { currentTap() } }
            .pointerInput(Unit) {
                var mode = DragMode.MOVE
                var base: GridSpan? = null
                var total = Offset.Zero
                detectDragGestures(
                    orientationLock = null,
                    // classify by the down position: the post-slop position drifts into the neighbouring zone
                    onDragStart = { down, _, _ ->
                        val y = down.position.y
                        val (top, bottom) = handles
                        // handle zones reach at most a quarter into the outline so short events keep a move area
                        val inner = minOf(touchPx, (size.height - 2 * touchPx) / 4)
                        mode = when {
                            top && y < touchPx + inner -> DragMode.START
                            bottom && y > size.height - touchPx - inner -> DragMode.END
                            else -> DragMode.MOVE
                        }
                        base = currentStart()
                        total = Offset.Zero
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        total += amount
                        base?.let { currentDrag(mode, it, total) }
                    },
                    onDragEnd = { currentEnd() },
                    onDragCancel = { currentEnd() },
                )
            },
    ) {
        Box(
            Modifier
                .padding(vertical = HandleTouch)
                .fillMaxSize()
                .padding(end = 1.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color.copy(alpha = 0.85f))
                .border(2.dp, color, RoundedCornerShape(4.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
        ) {
            Column {
                if (title.isNotEmpty()) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColorFor(color),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(timeText, style = MaterialTheme.typography.labelSmall, color = contentColorFor(color), maxLines = 1)
            }
        }
        if (showTopHandle) Handle(color, surface, Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = HandleTouch - 5.dp))
        if (showBottomHandle) {
            Handle(color, surface, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = HandleTouch - 5.dp))
        }
    }
}

@Composable
private fun Handle(color: Color, fill: Color, modifier: Modifier) {
    Box(
        modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(fill)
            .border(2.dp, color, CircleShape),
    )
}
