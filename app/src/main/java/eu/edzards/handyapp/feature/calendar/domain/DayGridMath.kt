package eu.edzards.handyapp.feature.calendar.domain

import kotlin.math.roundToInt

const val MINUTES_PER_DAY = 24 * 60

fun minutesToPx(minutes: Float, hourHeightPx: Float): Float = minutes * hourHeightPx / 60f

fun pxToMinutes(px: Float, hourHeightPx: Float): Float = px * 60f / hourHeightPx

fun snapMinutes(minutes: Float, step: Int): Int = (minutes / step).roundToInt() * step

/**
 * Whole days a day grid moves after a horizontal swipe released [offset] px from rest at [velocity] px/s, projecting
 * the fling; positive moves forward (content dragged left), at most [maxDays] either way.
 */
fun snapDays(offset: Float, velocity: Float, columnPx: Float, maxDays: Int): Int {
    if (columnPx <= 0f) return 0
    return (-(offset + velocity * 0.2f) / columnPx).roundToInt().coerceIn(-maxDays, maxDays)
}

/** Time span in minutes counted from midnight of the first visible day; may cover several days. */
data class GridSpan(val start: Int, val end: Int) {
    val duration get() = end - start

    /** Moves by [deltaMinutes], snapping the start to [step] and keeping the duration. */
    fun moved(deltaMinutes: Float, step: Int) = snapMinutes(start + deltaMinutes, step).let { GridSpan(it, it + duration) }

    fun withStartMovedBy(deltaMinutes: Float, step: Int) =
        copy(start = snapMinutes(start + deltaMinutes, step).coerceAtMost(end - step))

    fun withEndMovedBy(deltaMinutes: Float, step: Int) =
        copy(end = snapMinutes(end + deltaMinutes, step).coerceAtLeast(start + step))

    /** Part of this span inside day [dayIndex], as minutes of that day, or null if it does not touch the day. */
    fun segmentOn(dayIndex: Int): GridSpan? {
        val dayStart = dayIndex * MINUTES_PER_DAY
        val s = maxOf(start, dayStart)
        val e = minOf(end, dayStart + MINUTES_PER_DAY)
        return if (s < e) GridSpan(s - dayStart, e - dayStart) else null
    }
}

/** Moves the span by [days] whole days, keeping its start day within [bounds]. */
fun GridSpan.shiftedDays(days: Int, bounds: IntRange): GridSpan {
    val startDay = Math.floorDiv(start, MINUTES_PER_DAY)
    val shift = ((startDay + days).coerceIn(bounds) - startDay) * MINUTES_PER_DAY
    return GridSpan(start + shift, end + shift)
}

/** What a drag on an event outline changes: its start, its end, or its position. */
enum class DragMode { START, END, MOVE }

/** The span after a drag by [deltaMinutes] and, for [DragMode.MOVE], [deltaDays] within [dayBounds]; snapped to [step]. */
fun GridSpan.dragged(mode: DragMode, deltaMinutes: Float, deltaDays: Int, step: Int, dayBounds: IntRange): GridSpan = when (mode) {
    DragMode.START -> withStartMovedBy(deltaMinutes, step)
    DragMode.END -> withEndMovedBy(deltaMinutes, step)
    DragMode.MOVE -> moved(deltaMinutes, step).shiftedDays(deltaDays, dayBounds)
}

/** Horizontal placement within a day column: [left] and [width] are fractions of the column width. */
data class Placement(val left: Float, val width: Float, val depth: Int)

/**
 * Google-Calendar-style overlap layout for one day. Events starting within [nestThreshold] minutes of each other
 * share the width side by side; an event starting later on top of a running one is drawn above it, indented.
 */
fun <K> layoutOverlaps(
    spans: Map<K, GridSpan>,
    nestThreshold: Int = 30,
    indent: Float = 0.12f,
    maxDepth: Int = 4,
): Map<K, Placement> {
    class Group(val firstStart: Int, var end: Int, val depth: Int, val members: MutableList<Pair<K, GridSpan>>)

    val sorted = spans.entries.sortedWith(compareBy({ it.value.start }, { -it.value.duration }))
    val groups = mutableListOf<Group>()
    for ((key, span) in sorted) {
        val last = groups.lastOrNull()
        if (last != null && span.start < last.firstStart + nestThreshold && span.start < last.end) {
            last.members += key to span
            last.end = maxOf(last.end, span.end)
        } else {
            val depth = groups.filter { it.end > span.start }.maxOfOrNull { it.depth + 1 } ?: 0
            groups += Group(span.start, span.end, depth, mutableListOf(key to span))
        }
    }

    val result = mutableMapOf<K, Placement>()
    for (group in groups) {
        val columnEnds = mutableListOf<Int>()
        val columnOf = group.members.associate { (key, span) ->
            val free = columnEnds.indexOfFirst { it <= span.start }
            val column = if (free >= 0) free else columnEnds.size.also { columnEnds += 0 }
            columnEnds[column] = span.end
            key to column
        }
        val left = indent * minOf(group.depth, maxDepth)
        val width = (1f - left) / columnEnds.size
        columnOf.forEach { (key, column) -> result[key] = Placement(left + column * width, width, group.depth) }
    }
    return result
}
