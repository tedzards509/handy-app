package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class EventEditorTest {
    @get:Rule val rule = createComposeRule()

    private val zone = ZoneId.of("Europe/Berlin")
    private var saved: EventDraft? = null
    private var deleted: String? = null

    private val day = LocalDate.parse("2030-01-07")

    private fun setEditor(
        isNew: Boolean = true,
        event: Event = Event(calendarId = "c", title = "Run", start = day.atTime(9, 0).atZone(zone).toInstant(), end = day.atTime(10, 0).atZone(zone).toInstant()),
    ) {
        rule.setContent {
            EventEditor(
                draft = EventDraft(event, reminders = emptyList(), isNew = isNew, readOnly = false),
                categories = emptyList(),
                zone = zone,
                onSave = { saved = it },
                onDelete = { deleted = it },
                onDismiss = {},
                onAddCategory = {},
            )
        }
    }

    @Test
    fun slotKindHidesEventOnlyRows() {
        setEditor()
        rule.onNodeWithText("Category slot").performClick()
        rule.onNodeWithText("All day").assertDoesNotExist()
        rule.onNodeWithText("Event").performClick()
        rule.onNodeWithText("All day").assertExists()
    }

    @Test
    fun deadlineKeepsItsKindAndActivity() {
        val start = day.atStartOfDay(zone).toInstant()
        val deadline = Event(
            calendarId = "deadlines", title = "Taxes", start = start, end = day.plusDays(1).atStartOfDay(zone).toInstant(),
            allDay = true, kind = EventKind.DEADLINE, activityIdeaId = "a",
        )
        setEditor(isNew = false, event = deadline)
        rule.onNodeWithText("Category slot").assertDoesNotExist()
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle {
            val event = checkNotNull(saved).event
            assertEquals(EventKind.DEADLINE, event.kind)
            assertEquals("a", event.activityIdeaId)
        }
    }

    @Test
    fun allDayRowIsALabelledSwitch() {
        setEditor()
        val switch = rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        switch.assertIsOff()
        rule.onNodeWithText("All day").performClick()
        switch.assertIsOn()
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle { assertTrue(checkNotNull(saved).event.allDay) }
    }

    @Test
    fun deleteAsksForConfirmation() {
        setEditor(isNew = false)
        rule.onNodeWithContentDescription("Delete").performClick()
        rule.runOnIdle { assertNull(deleted) }
        rule.onNodeWithText("Delete event?").assertExists()
        rule.onNodeWithText("Delete").performClick()
        rule.runOnIdle { assertNotNull(deleted) }
    }
}
