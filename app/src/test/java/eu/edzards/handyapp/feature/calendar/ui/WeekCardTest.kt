package eu.edzards.handyapp.feature.calendar.ui

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class WeekCardTest {
    @get:Rule val rule = createComposeRule()

    private val templates = listOf(ScheduleTemplate("a", "Term"), ScheduleTemplate("b", "Holiday"))
    private val applied = mutableListOf<String?>()
    private val notes = mutableListOf<String>()

    private fun setCard(templateId: String?) = rule.setContent {
        WeekCard(LocalDate.parse("2030-01-07"), false, templates, templateId, "", { applied += it }, { notes += it })
    }

    @Test
    fun weekWithoutTemplateAppliesAtOnceAndEditsTheNote() {
        setCard(templateId = null)
        rule.onNodeWithText("No template").performClick()
        rule.onNodeWithText("Term").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("Exam")
        rule.runOnIdle {
            assertEquals(listOf<String?>("a"), applied)
            assertEquals(listOf("Exam"), notes)
        }
    }

    @Test
    fun replacingOrClearingAnAppliedTemplateAsksFirst() {
        setCard(templateId = "a")
        rule.onNodeWithText("Term").performClick()
        rule.onNodeWithText("Holiday").performClick()
        rule.onNodeWithText("Replace Term?").assertExists()
        rule.onNodeWithText("Cancel").performClick()
        rule.runOnIdle { assertEquals(emptyList<String?>(), applied) }

        rule.onNodeWithText("Term").performClick()
        rule.onNodeWithText("No template").performClick()
        rule.onNodeWithText("Remove").performClick()
        rule.runOnIdle { assertEquals(listOf<String?>(null), applied) }
    }

    @Test
    fun templateListOpensOnTapAndAssignsFromTheTrailingButton() {
        val opened = mutableListOf<String>()
        val assigned = mutableListOf<String>()
        rule.setContent { TemplateList(templates, { opened += it }, { assigned += it }) }
        rule.onNodeWithText("Holiday").performClick()
        rule.onAllNodesWithContentDescription("Assign to weeks")[0].performClick()
        rule.runOnIdle {
            assertEquals(listOf("b"), opened)
            assertEquals(listOf("a"), assigned)
        }
    }
}
