package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MarkdownEditorTest {
    @get:Rule val rule = createComposeRule()

    private val opened = mutableListOf<String>()
    private lateinit var controller: EditorController
    private lateinit var density: Density

    private fun show(text: String, toolbar: Boolean = false) {
        val state = TextFieldState(text)
        rule.setContent {
            val scope = rememberCoroutineScope()
            controller = remember { EditorController(state, scope, settleMillis = 0) }
            density = LocalDensity.current
            val uriHandler = remember { object : UriHandler { override fun openUri(uri: String) { opened += uri } } }
            CompositionLocalProvider(LocalUriHandler provides uriHandler) {
                Column {
                    if (toolbar) FormattingToolbar(controller, onLink = {}, onItemsDeleted = {})
                    MarkdownEditor(controller, remember { FocusRequester() }, onEditLink = {}, onItemsDeleted = {})
                }
            }
        }
    }

    /** Root position of the stored character [stored] (no toolbar above the editor). */
    private fun positionOf(stored: Int): Offset {
        val layout = controller.layout!!()!!
        val box = layout.getBoundingBox(controller.currentMap().toDisplayed(stored))
        return with(density) { Offset(TextStart.toPx(), TextTop.toPx()) } + box.center
    }

    private fun field() = rule.onNode(hasSetTextAction())

    @Test
    fun tappingCheckboxInReadingStateTogglesWithoutFocus() {
        show("Groceries\n- [ ] milk\n- [ ] eggs")
        val position = rule.runOnIdle { positionOf(controller.lines[1].markerStart) }
        rule.onRoot().performTouchInput { click(position) }
        rule.runOnIdle { assertEquals("Groceries\n- [ ] eggs\n- [x] milk", controller.state.text.toString()) }
        field().assertIsNotFocused()
    }

    @Test
    fun tappingLinkInReadingStateOpensIt() {
        show("Title\n[link](https://e.com) after")
        val position = rule.runOnIdle { positionOf(8) }
        rule.onRoot().performTouchInput { click(position) }
        rule.runOnIdle { assertEquals(listOf("https://e.com"), opened) }
        field().assertIsNotFocused()
    }

    @Test
    fun tappingLinkInEditingStatePlacesCursor() {
        show("Title\n[link](https://e.com) after")
        field().performSemanticsAction(SemanticsActions.RequestFocus)
        field().assertIsFocused()
        val position = rule.runOnIdle { positionOf(8) }
        rule.onRoot().performTouchInput { click(position) }
        rule.runOnIdle {
            assertTrue(opened.isEmpty())
            val selection = controller.state.selection
            assertTrue("$selection", selection.collapsed && selection.start in 7..9)
        }
    }

    @Test
    fun toolbarButtonsProduceMarkdownAndShowActiveState() {
        show("word", toolbar = true)
        field().performSemanticsAction(SemanticsActions.RequestFocus)
        rule.runOnIdle { controller.state.edit { selection = TextRange(0, 4) } }
        rule.onNodeWithContentDescription("Bold").performScrollTo().assertIsOff().performClick()
        rule.runOnIdle { assertEquals("**word**", controller.state.text.toString()) }
        rule.onNodeWithContentDescription("Bold").assertIsOn()
        rule.onNodeWithContentDescription("Checklist").performScrollTo().performClick()
        rule.runOnIdle { assertEquals("- [ ] **word**", controller.state.text.toString()) }
        rule.onNodeWithContentDescription("Checklist").assertIsOn()
        rule.onNodeWithContentDescription("Numbered list").performScrollTo().performClick()
        rule.runOnIdle { assertEquals("1. **word**", controller.state.text.toString()) }
        rule.onNodeWithContentDescription("Checklist").assertIsOff()
        rule.onNodeWithContentDescription("Text style").performScrollTo().performClick()
        rule.runOnIdle { assertEquals("# **word**", controller.state.text.toString()) }
    }

    @Test
    fun listAndQuoteLinesRenderWithoutExtraBlankLines() {
        show("- a\n- b\n> c\n> d\nend")
        rule.runOnIdle { assertEquals(5, controller.layout!!.invoke()!!.lineCount) }
    }

    @Test
    fun headingsGetSpacingByLevelWithoutExtraLines() {
        show("# A\nbody\n## B\n### C\nend")
        rule.runOnIdle {
            val layout = controller.layout!!.invoke()!!
            assertEquals(5, layout.lineCount)
            val heights = (0 until 5).map { layout.getLineBottom(it) - layout.getLineTop(it) }
            assertTrue(heights.toString(), heights[0] > heights[2] && heights[2] > heights[3] && heights[3] > heights[1])
        }
    }

    @Test
    fun tappingPastTheEndOfLinesAroundAHeadingPlacesCursorAtThatLineEnd() {
        show("Title\nbefore\n## Head\nafter")
        for ((lastChar, lineEnd) in listOf(11 to 12, 19 to 20)) { // "before", "## Head"
            val position = rule.runOnIdle { positionOf(lastChar) }.let { it.copy(x = it.x + 200f) }
            rule.onRoot().performTouchInput { click(position) }
            rule.runOnIdle { assertEquals(TextRange(lineEnd), controller.state.selection) }
        }
        field().assertIsFocused()
    }
}
