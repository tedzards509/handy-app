package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class DayGridSwipeTest {
    @get:Rule val rule = createComposeRule()

    private val start = LocalDate.parse("2026-11-16")
    private val moves = mutableListOf<Int>()
    private val column get() = with(rule.density) { ((400.dp - 48.dp) / 3).toPx() }

    private fun setGrid() = rule.setContent {
        DayGrid(
            days = List(3) { start.plusDays(it.toLong()) },
            events = emptyList(),
            zone = ZoneId.of("Europe/Berlin"),
            colorOf = { Color.Red },
            isEditable = { true },
            onEventClick = {},
            onCreate = { _, _ -> },
            onRetime = { _, _, _ -> },
            modifier = Modifier.size(400.dp, 600.dp),
            onSwipe = { moves += it },
        )
    }

    @Test
    fun neighbouringDaysAreComposedAndASwipeSnapsToOneDay() {
        setGrid()
        rule.onNodeWithText("19").assertExists()
        rule.onNodeWithText("13").assertExists()
        rule.onRoot().performTouchInput { swipeLeft(centerX, centerX - column, durationMillis = 1000) }
        rule.runOnIdle { assertEquals(listOf(1), moves) }
    }

    @Test
    fun aDragDuringTheSettleAnimationCancelsItsDayChange() {
        setGrid()
        rule.mainClock.autoAdvance = false
        rule.onRoot().performTouchInput { swipeLeft(centerX, centerX - 0.6f * column, durationMillis = 1000) }
        rule.onRoot().performTouchInput {
            down(center)
            moveBy(Offset(-(viewConfiguration.touchSlop + 10f), 0f))
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.runOnIdle { assertEquals(emptyList<Int>(), moves) }
        rule.onRoot().performTouchInput { up() }
        rule.mainClock.advanceTimeBy(2_000)
        rule.runOnIdle { assertEquals(listOf(1), moves) }
    }
}
