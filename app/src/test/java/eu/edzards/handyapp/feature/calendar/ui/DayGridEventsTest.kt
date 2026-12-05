package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.calendar.domain.Event
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class DayGridEventsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun tappingAnEventBlockOrItsClickActionOpensIt() {
        val zone = ZoneId.of("Europe/Berlin")
        val day = LocalDate.parse("2030-01-07")
        val event = Event(
            calendarId = "c",
            title = "Dentist",
            start = day.atTime(9, 0).atZone(zone).toInstant(),
            end = day.atTime(10, 0).atZone(zone).toInstant(),
        )
        val opened = mutableListOf<String>()
        rule.setContent {
            DayGrid(
                days = listOf(day),
                events = listOf(event),
                zone = zone,
                colorOf = { Color.Red },
                isEditable = { true },
                onEventClick = { opened += it.title },
                onCreate = { _, _ -> },
                onRetime = { _, _, _ -> },
                modifier = Modifier.size(400.dp, 600.dp),
            )
        }
        rule.onNodeWithText("Dentist", substring = true).performClick()
        rule.runOnIdle { assertEquals(listOf("Dentist"), opened) }
        rule.onNodeWithText("Dentist", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        rule.runOnIdle { assertEquals(listOf("Dentist", "Dentist"), opened) }
    }
}
