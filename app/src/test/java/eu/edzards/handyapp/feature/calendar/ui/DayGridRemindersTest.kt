package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class DayGridRemindersTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun remindersOfShownDaysAppearAtTheirTimeWithEditAndDone() {
        val zone = ZoneId.of("Europe/Berlin")
        val day = LocalDate.parse("2030-01-07")
        val shown = Reminder(id = "shown", title = "Water plants", anchorAt = day.atTime(8, 0).atZone(zone).toInstant())
        val other = Reminder(id = "other", title = "Call", anchorAt = day.plusDays(1).atTime(8, 0).atZone(zone).toInstant())
        val clicked = mutableListOf<String>()
        val done = mutableListOf<String>()
        rule.setContent {
            DayGrid(
                days = listOf(day),
                events = emptyList(),
                zone = zone,
                colorOf = { Color.Red },
                isEditable = { true },
                onEventClick = {},
                onCreate = { _, _ -> },
                onRetime = { _, _, _ -> },
                modifier = Modifier.size(400.dp, 600.dp),
                reminders = listOf(shown, other),
                onReminderClick = { clicked += it.id },
                onReminderDone = { done += it.id },
            )
        }
        rule.onNodeWithText("Call").assertDoesNotExist()
        rule.onNodeWithText("Water plants").performClick()
        rule.onNodeWithContentDescription("Done").performClick()
        rule.runOnIdle {
            assertEquals(listOf("shown"), clicked)
            assertEquals(listOf("shown"), done)
        }
    }
}
