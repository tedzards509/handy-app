package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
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

    @Test
    fun neighbouringDaysAreComposedAndASwipeSnapsToOneDay() {
        val moves = mutableListOf<Int>()
        val start = LocalDate.parse("2026-11-16")
        rule.setContent {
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
        rule.onNodeWithText("19").assertExists()
        rule.onNodeWithText("13").assertExists()
        val column = with(rule.density) { ((400.dp - 48.dp) / 3).toPx() }
        rule.onRoot().performTouchInput { swipeLeft(centerX, centerX - column, durationMillis = 1000) }
        rule.runOnIdle { assertEquals(listOf(1), moves) }
    }
}
