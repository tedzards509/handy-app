package eu.edzards.handyapp.feature.diary

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption
import eu.edzards.handyapp.feature.diary.ui.FieldDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FieldDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun newChoiceFieldSavesAddedAndPendingOptions() {
        var saved: Triple<String, DiaryFieldType, List<String>>? = null
        rule.setContent {
            FieldDialog(null, onDismiss = {}, onSave = { l, t, o -> saved = Triple(l, t, o.map { it.label }) })
        }
        rule.onNodeWithText("New field").assertExists()
        rule.onNodeWithText("Label").performTextInput("Sport")
        rule.onNodeWithText("Multiple").performClick()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Add option").performTextInput("Run")
        rule.onNodeWithText("Run").performImeAction()
        rule.onNodeWithText("Add option").performTextInput("Swim")
        rule.onNodeWithText("Save").performClick()
        assertEquals(Triple("Sport", DiaryFieldType.CHOICE, listOf("Run", "Swim")), saved)
    }

    @Test
    fun editRemovesOption() {
        val field = DiaryField(label = "Meal", type = DiaryFieldType.SINGLE_CHOICE, options = listOf(DiaryOption(label = "A"), DiaryOption(label = "B")))
        var saved: List<String>? = null
        rule.setContent { FieldDialog(field, onDismiss = {}, onSave = { _, _, o -> saved = o.map { it.label } }) }
        rule.onNodeWithText("Edit field").assertExists()
        rule.onAllNodesWithContentDescription("Remove option")[0].performClick()
        rule.onNodeWithText("Save").performClick()
        assertEquals(listOf("B"), saved)
    }
}
