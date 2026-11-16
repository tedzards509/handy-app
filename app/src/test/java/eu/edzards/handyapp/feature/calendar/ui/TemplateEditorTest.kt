package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.calendar.domain.ScheduleItem
import eu.edzards.handyapp.feature.calendar.domain.toScheduleItem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class TemplateEditorTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun templateItemsUseTheEventEditorWithWeekdayAndLocation() {
        val item = ScheduleItem(templateId = "t", dayOfWeek = DayOfWeek.WEDNESDAY, start = LocalTime.of(9, 0), end = LocalTime.of(10, 0), title = "Lecture")
        var saved: EventDraft? = null
        rule.setContent {
            EventEditor(
                draft = item.toDraft(isNew = false),
                calendars = emptyList(),
                categories = emptyList(),
                zone = TEMPLATE_ZONE,
                onSave = { saved = it },
                onDelete = {},
                onDismiss = {},
                onAddCategory = {},
                template = true,
            )
        }
        rule.onNodeWithText("Wednesday").assertExists()
        rule.onNodeWithText("Default calendar").assertExists()
        rule.onNodeWithText("All day").assertDoesNotExist()
        rule.onNode(hasSetTextAction() and hasText("Location")).performTextInput("Hall")
        rule.onNodeWithText("Save").performClick()

        rule.runOnIdle {
            val draft = checkNotNull(saved)
            assertEquals(
                item.copy(location = "Hall"),
                draft.event.toScheduleItem("t", draft.reminders, TEMPLATE_WEEK, TEMPLATE_ZONE),
            )
        }
    }
}
