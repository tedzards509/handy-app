package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedComponentsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun editorDialogShowsDeleteOnlyWithHandlerAndGatesSave() {
        var saved = false
        var deleted = false
        rule.setContent {
            EditorDialog(onDismiss = {}, onSave = { saved = true }, saveEnabled = false, onDelete = { deleted = true }) { Text("Body") }
        }
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Delete").performClick()
        assertTrue(deleted)
        assertEquals(false, saved)
    }

    @Test
    fun dragReorderColumnReportsMoveOnDrop() {
        val moves = mutableListOf<Pair<Int, Int>>()
        rule.setContent {
            DragReorderColumn(listOf("a", "b", "c"), key = { it }, onMove = { from, to -> moves += from to to }) {
                Text(it, Modifier.height(50.dp))
            }
        }
        val step = with(rule.density) { 60.dp.toPx() }
        rule.onAllNodesWithContentDescription("Reorder")[0].performTouchInput {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop + 1f))
            moveBy(Offset(0f, step))
            up()
        }
        rule.runOnIdle { assertEquals(listOf(0 to 1), moves) }
    }

    @Test
    fun dragReorderColumnOffersAccessibilityMoves() {
        val moves = mutableListOf<Pair<Int, Int>>()
        rule.setContent {
            DragReorderColumn(listOf("a", "b", "c"), key = { it }, onMove = { from, to -> moves += from to to }) { Text(it) }
        }
        val handle = rule.onAllNodesWithContentDescription("Reorder")[2].fetchSemanticsNode()
        rule.runOnIdle {
            handle.config[SemanticsActions.CustomActions].first { it.label == "Move up" }.action()
            assertEquals(listOf(2 to 1), moves)
        }
    }

    @Test
    fun colorPickerSelectsPresetsAndRevealsCustomSliders() {
        var color = COLOR_PRESETS.first()
        rule.setContent { ColorPicker(color, { color = it }) }
        rule.onNodeWithContentDescription("Sage").performClick()
        assertEquals(COLOR_PRESETS[2], color)
        rule.onNodeWithContentDescription("Custom color").performClick()
        rule.onNodeWithContentDescription("Hue").assertIsEnabled()
    }

    @Test
    fun expandableFabRevealsActionsAndFoldsAfterOne() {
        val picked = mutableListOf<String>()
        rule.setContent {
            ExpandableFab(
                "Create",
                listOf(FabAction("Event", Icons.Filled.Add) { picked += "event" }, FabAction("Reminder", Icons.Filled.Add) { picked += "reminder" }),
            )
        }
        rule.onNodeWithContentDescription("Reminder").assertDoesNotExist()
        rule.onNodeWithContentDescription("Create").performClick()
        rule.onNodeWithContentDescription("Reminder").performClick()
        rule.runOnIdle { assertEquals(listOf("reminder"), picked) }
        rule.onNodeWithContentDescription("Event").assertDoesNotExist()
    }
}
