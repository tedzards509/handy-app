package eu.edzards.handyapp.core.ui

import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
    fun subScreenScaffoldShowsTitleAndGoesBack() {
        var back = 0
        rule.setContent { SubScreenScaffold(title = { Text("Fields") }, onBack = { back++ }) }
        rule.onNodeWithText("Fields").assertExists()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.runOnIdle { assertEquals(1, back) }
    }

    @Test
    fun screenScaffoldTitleIsALabelledButtonOnlyWithHandler() {
        var clicks = 0
        rule.setContent { ScreenScaffold(title = "May 2030", onOpenDrawer = {}, onTitleClick = { clicks++ }, titleClickLabel = "Select date") }
        rule.onNode(hasText("May 2030") and hasClickAction()).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
        ).assert(
            SemanticsMatcher("click label") { it.config[SemanticsActions.OnClick].label == "Select date" },
        ).performSemanticsAction(SemanticsActions.OnClick)
        rule.runOnIdle { assertEquals(1, clicks) }
    }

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
    fun dateBadgeShowsTheDayNumber() {
        rule.setContent { DateBadge(7, highlighted = true, size = 32.dp, style = TextStyle.Default) }
        rule.onNodeWithText("7").assertExists()
    }

    @Test
    fun nameColorDialogConfirmsTrimmedNameAndPickedColor() {
        var result: Pair<String, Int>? = null
        rule.setContent {
            NameColorDialog("New", initialName = "", initialColor = COLOR_PRESETS.first(), showName = true, onDismiss = {}) { name, color ->
                result = name to color
            }
        }
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Name").performTextInput(" Work ")
        rule.onNodeWithContentDescription("Sage").performClick()
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle { assertEquals("Work" to COLOR_PRESETS[2], result) }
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
    fun dragReorderColumnReportsDropAgainstItemsChangedDuringDrag() {
        val moves = mutableListOf<Pair<Int, Int>>()
        var items by mutableStateOf(listOf("a", "b", "c"))
        rule.setContent {
            DragReorderColumn(items, key = { it }, onMove = { from, to -> moves += from to to }) {
                Text(it, Modifier.height(50.dp))
            }
        }
        val step = with(rule.density) { 60.dp.toPx() }
        val handle = rule.onAllNodesWithContentDescription("Reorder")[0]
        handle.performTouchInput {
            down(center)
            moveBy(Offset(0f, viewConfiguration.touchSlop + 1f))
            moveBy(Offset(0f, step))
        }
        rule.runOnIdle { items = listOf("c", "b", "a") }
        handle.performTouchInput { up() }
        rule.runOnIdle { assertEquals(listOf(2 to 1), moves) }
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
    fun colorPickerSelectsPresetsAndSavesCustomColorFromDialog() {
        var color = COLOR_PRESETS.first()
        rule.setContent { ColorPicker(color, { color = it }) }
        rule.onNodeWithContentDescription("Sage").performClick()
        assertEquals(COLOR_PRESETS[2], color)
        rule.onNodeWithContentDescription("Custom color").performClick()
        rule.onNodeWithContentDescription("Hue").assertIsEnabled()
        rule.onNodeWithText("Hex").performTextReplacement("#12abEF")
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle { assertEquals(0xFF12ABEF.toInt(), color) }
    }

    @Test
    fun singleChoiceButtonGroupSelectsAndExposesRadioState() {
        var picked by mutableStateOf<String?>("A")
        rule.setContent { SingleChoiceButtonGroup(listOf("A", "B"), picked, { picked = it }, { it }) }
        rule.onNodeWithText("A").assertIsSelected()
        rule.onNodeWithText("B").assertIsNotSelected().performClick()
        rule.onNodeWithText("B").assertIsSelected()
        rule.runOnIdle { assertEquals("B", picked) }
    }

    @Test
    fun multiChoiceButtonGroupTogglesOptions() {
        var picked by mutableStateOf(setOf("A"))
        rule.setContent {
            MultiChoiceButtonGroup(listOf("A", "B"), picked, { picked = if (it in picked) picked - it else picked + it }, { it }, connected = false)
        }
        rule.onNodeWithText("B").performClick()
        rule.onNodeWithText("A").performClick()
        rule.onNodeWithText("B").assertIsOn()
        rule.runOnIdle { assertEquals(setOf("B"), picked) }
    }

    @Test
    fun buttonGroupCornersRoundOuterEndsAndMorphOnSelection() {
        assertEquals(20.dp to 8.dp, groupCorners(selected = false, index = 0, count = 3, connected = true))
        assertEquals(8.dp to 8.dp, groupCorners(selected = false, index = 1, count = 3, connected = true))
        assertEquals(20.dp to 20.dp, groupCorners(selected = true, index = 1, count = 3, connected = true))
        assertEquals(12.dp to 12.dp, groupCorners(selected = true, index = 0, count = 1, connected = false))
    }

    @Test
    fun notificationOffsetPickerRemovesAddsPresetsAndCustomTimes() {
        var offsets by mutableStateOf(listOf(15))
        rule.setContent { NotificationOffsetPicker(offsets, { offsets = it }) }
        rule.onNodeWithText("15 minutes before").assertExists()
        rule.onNodeWithContentDescription("Remove").performClick()
        rule.onNodeWithText("Add notification").performClick()
        rule.onNodeWithText("1 hour before").performClick()
        rule.onNodeWithText("Add notification").performClick()
        rule.onNodeWithText("Custom time").performClick()
        rule.onNodeWithText("Amount").performTextInput("30")
        rule.onNodeWithText("Save").performClick()
        rule.onNodeWithText("30 hours before").assertExists()
        rule.runOnIdle { assertEquals(listOf(60, 1800), offsets) }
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
