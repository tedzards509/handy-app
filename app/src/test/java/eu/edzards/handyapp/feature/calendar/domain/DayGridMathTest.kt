package eu.edzards.handyapp.feature.calendar.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayGridMathTest {
    @Test
    fun `time and pixels convert both ways`() {
        assertEquals(90f, minutesToPx(90f, 60f), 0.001f)
        assertEquals(45f, pxToMinutes(90f, 120f), 0.001f)
    }

    @Test
    fun `snapping rounds to nearest step`() {
        assertEquals(15, snapMinutes(22f, 15))
        assertEquals(30, snapMinutes(23f, 15))
        assertEquals(-15, snapMinutes(-10f, 15))
    }

    @Test
    fun `swipe snaps to whole days, projects flings and stays within the composed days`() {
        assertEquals(0, snapDays(-40f, 0f, 100f, 3))
        assertEquals(1, snapDays(-60f, 0f, 100f, 3))
        assertEquals(-2, snapDays(180f, 0f, 100f, 3))
        assertEquals(1, snapDays(-20f, -400f, 100f, 3))
        assertEquals(3, snapDays(-250f, -5000f, 100f, 3))
        assertEquals(0, snapDays(-60f, 0f, 0f, 3))
    }

    @Test
    fun `move keeps duration and snaps start`() {
        assertEquals(GridSpan(615, 675), GridSpan(600, 660).moved(17f, 15))
    }

    @Test
    fun `resize never goes below one step`() {
        val span = GridSpan(600, 660)
        assertEquals(GridSpan(645, 660), span.withStartMovedBy(120f, 15))
        assertEquals(GridSpan(600, 615), span.withEndMovedBy(-120f, 15))
        assertEquals(GridSpan(540, 660), span.withStartMovedBy(-58f, 15))
    }

    @Test
    fun `day shift keeps the start day within bounds`() {
        val span = GridSpan(MINUTES_PER_DAY + 600, MINUTES_PER_DAY + 660)
        assertEquals(GridSpan(2 * MINUTES_PER_DAY + 600, 2 * MINUTES_PER_DAY + 660), span.shiftedDays(1, 1..3))
        assertEquals(GridSpan(3 * MINUTES_PER_DAY + 600, 3 * MINUTES_PER_DAY + 660), span.shiftedDays(5, 1..3))
        assertEquals(span, span.shiftedDays(-1, 1..3))
    }

    @Test
    fun `drag modes resize or move across days`() {
        val span = GridSpan(600, 660)
        assertEquals(GridSpan(630, 660), span.dragged(DragMode.START, 30f, 1, 15, 0..2))
        assertEquals(GridSpan(600, 690), span.dragged(DragMode.END, 30f, 1, 15, 0..2))
        assertEquals(GridSpan(MINUTES_PER_DAY + 630, MINUTES_PER_DAY + 690), span.dragged(DragMode.MOVE, 30f, 1, 15, 0..2))
    }

    @Test
    fun `span crossing midnight splits into day segments`() {
        val span = GridSpan(23 * 60, 25 * 60)
        assertEquals(GridSpan(23 * 60, MINUTES_PER_DAY), span.segmentOn(0))
        assertEquals(GridSpan(0, 60), span.segmentOn(1))
        assertNull(span.segmentOn(2))
    }

    @Test
    fun `non overlapping events take full width`() {
        val layout = layoutOverlaps(mapOf("a" to GridSpan(0, 60), "b" to GridSpan(60, 120)))
        assertEquals(Placement(0f, 1f, 0), layout["a"])
        assertEquals(Placement(0f, 1f, 0), layout["b"])
    }

    @Test
    fun `events starting together sit side by side`() {
        val layout = layoutOverlaps(mapOf("a" to GridSpan(540, 600), "b" to GridSpan(550, 660)))
        assertEquals(0.5f, layout.getValue("a").width, 0.001f)
        assertEquals(0.5f, layout.getValue("b").width, 0.001f)
        assertEquals(setOf(0f, 0.5f), setOf(layout.getValue("a").left, layout.getValue("b").left))
    }

    @Test
    fun `short event later in a long one is nested on top`() {
        val layout = layoutOverlaps(mapOf("long" to GridSpan(540, 720), "short" to GridSpan(600, 630)))
        assertEquals(Placement(0f, 1f, 0), layout["long"])
        val short = layout.getValue("short")
        assertEquals(1, short.depth)
        assertTrue(short.left > 0f)
        assertEquals(1f, short.left + short.width, 0.001f)
    }

    @Test
    fun `free column is reused within a group`() {
        val layout = layoutOverlaps(
            mapOf("a" to GridSpan(540, 560), "b" to GridSpan(545, 700), "c" to GridSpan(560, 600)),
        )
        assertEquals(0.5f, layout.getValue("a").width, 0.001f)
        assertEquals(layout.getValue("a").left, layout.getValue("c").left, 0.001f)
    }
}
