package eu.edzards.handyapp.feature.notes.ui.editor

import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Drives the editor through a real InputConnection, the way a soft keyboard does. */
@OptIn(ExperimentalFoundationApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MarkdownEditorImeTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var controller: EditorController
    private lateinit var density: Density
    private lateinit var view: View

    private var state by mutableStateOf<TextFieldState?>(null)

    /** Shows a fresh, unfocused editor with [text]; may be called several times in one test. */
    private fun show(text: String) {
        val first = state == null
        state = TextFieldState(text)
        if (first) {
            rule.setContent {
                val current = state!!
                key(current) {
                    val scope = rememberCoroutineScope()
                    controller = remember { EditorController(current, scope, settleMillis = 0) }
                    density = LocalDensity.current
                    view = LocalView.current
                    MarkdownEditor(controller, remember { FocusRequester() }, onEditLink = {}, onItemsDeleted = {})
                }
            }
        }
        rule.waitForIdle()
    }

    private val text get() = rule.runOnIdle { controller.state.text.toString() }
    private val selection get() = rule.runOnIdle { controller.state.selection }

    /** Taps the character at [offset], moved by [dx] pixels, or at the right edge of the text past its line's end. */
    private fun tap(offset: Int, dx: Float = 0f, pastLineEnd: Boolean = false) {
        val position = rule.runOnIdle {
            val layout = controller.layout!!()!!
            val center = layout.getBoundingBox(offset).center
            val x = if (pastLineEnd) layout.size.width - 2f else center.x + dx
            with(density) { Offset(TextStart.toPx(), TextTop.toPx()) } + Offset(x, center.y)
        }
        rule.onAllNodes(isRoot()).onFirst().performTouchInput { click(position) }
        rule.waitForIdle()
    }

    /** Focuses the field with a tap on the first character, then places the cursor at [cursor]. */
    private fun focusAt(cursor: Int) {
        tap(0)
        rule.runOnIdle { controller.state.edit { selection = TextRange(cursor) } }
        rule.waitForIdle()
    }

    private fun <T> ime(block: InputConnection.() -> T): T {
        val result = rule.runOnIdle { view.onCreateInputConnection(EditorInfo())!!.block() }
        rule.waitForIdle()
        return result
    }

    private fun InputConnection.enterKey() {
        sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }

    private val everyMarker = "# Title\n**bold** *it* ~~s~~ `c` \\* [link](https://e.com)\n" +
        "https://example.com/a-very-long-path-that-goes-on\n## Head\n```\ncode\n```\n- [ ] task\n> quote\n---\nsome text"

    @Test
    fun keyboardReadsTheStoredTextAndSelection() {
        show(everyMarker)
        val cursor = everyMarker.length - 2
        focusAt(cursor)
        ime {
            assertEquals(everyMarker.substring(0, cursor), getTextBeforeCursor(1000, 0).toString())
            assertEquals(everyMarker.substring(cursor), getTextAfterCursor(1000, 0).toString())
            val extracted = getExtractedText(ExtractedTextRequest(), 0)
            assertEquals(everyMarker, extracted.text.toString())
            assertEquals(cursor, extracted.selectionStart)
        }
    }

    @Test
    fun composingByAbsoluteOffsetsEditsTheStoredText() {
        show(everyMarker)
        val word = everyMarker.lastIndexOf("text")
        focusAt(word + 2)
        ime {
            setComposingRegion(word, word + 4)
            setComposingText("TEXT", 1)
            finishComposingText()
        }
        assertEquals(everyMarker.replace("some text", "some TEXT"), text)
    }

    @Test
    fun composingAWordAtALineEndNextToHiddenMarkers() {
        show("Title\n**bold** end\n## Next")
        tap(17, pastLineEnd = true)
        assertEquals(TextRange(18), selection)
        ime {
            setComposingText("wo", 1)
            setComposingText("word", 1)
            finishComposingText()
            setComposingRegion(15, 22)
            setComposingText("END", 1)
            finishComposingText()
        }
        assertEquals("Title\n**bold** END\n## Next", text)
    }

    @Test
    fun tappingPastTheEndOfLinesAroundAHeadingTypesThere() {
        val note = "Title\nbefore\n## Head\nafter"
        for ((lastChar, expected) in listOf(
            4 to "TitleX\nbefore\n## Head\nafter",
            11 to "Title\nbeforeX\n## Head\nafter",
            19 to "Title\nbefore\n## HeadX\nafter",
        )) {
            show(note)
            tap(lastChar, pastLineEnd = true)
            assertEquals(TextRange(lastChar + 1), selection)
            ime { commitText("X", 1) }
            assertEquals(expected, text)
        }
    }

    @Test
    fun tappingIntoAHiddenHeadingMarkerTypesAfterIt() {
        show("Title\nbody\n## Head\nafter")
        val head = 14
        val left = rule.runOnIdle { -controller.layout!!()!!.getBoundingBox(head).width / 2 + 1f }
        tap(head, dx = left)
        assertEquals(TextRange(head), selection)
        ime { commitText("X", 1) }
        assertEquals("Title\nbody\n## XHead\nafter", text)
    }

    @Test
    fun aCursorMovedIntoHiddenMarkersOfAnotherLineSnapsOut() {
        show("Title\n## Head\n**b** x")
        focusAt(2)
        rule.runOnIdle { controller.state.edit { selection = TextRange(6) } }
        assertEquals(TextRange(9), selection)
        rule.runOnIdle { controller.state.edit { selection = TextRange(15) } }
        assertEquals(TextRange(16), selection)
        rule.runOnIdle { controller.state.edit { selection = TextRange(14) } }
        assertEquals(TextRange(14), selection)
    }

    @Test
    fun enterMidLineInPlainText() {
        for (enter in listOf<InputConnection.() -> Unit>({ enterKey() }, { finishComposingText(); commitText("\n", 1) })) {
            show("Title\nsome text here")
            focusAt(13)
            ime {
                setComposingRegion(11, 15)
                enter()
            }
            assertEquals("Title\nsome te\nxt here", text)
            assertEquals(TextRange(14), selection)
        }
    }

    @Test
    fun enterMidListItemContinuesTheList() {
        for (enter in listOf<InputConnection.() -> Unit>({ enterKey() }, { finishComposingText(); commitText("\n", 1) })) {
            show("Title\n- alpha beta")
            focusAt(13)
            ime {
                setComposingRegion(8, 13)
                enter()
            }
            assertEquals("Title\n- alpha\n- beta", text)
            assertEquals(TextRange(16), selection)
            ime { commitText("x", 1) }
            assertEquals("Title\n- alpha\n- xbeta", text)
        }
    }

    @Test
    fun enterOnAnEmptyItemEndsTheList() {
        show("- a\n- ")
        focusAt(6)
        ime { commitText("\n", 1) }
        assertEquals("- a\n", text)
        assertEquals(TextRange(4), selection)
    }

    @Test
    fun backspaceAtLineStarts() {
        show("Title\n- a\nb")
        focusAt(10)
        ime { deleteSurroundingText(1, 0) }
        assertEquals("Title\n- ab", text)
        assertEquals(TextRange(9), selection)

        show("Title\n- a\n- b")
        focusAt(12)
        ime { deleteSurroundingText(1, 0) }
        assertEquals("Title\n- a\nb", text)
        assertEquals(TextRange(10), selection)
    }

    @Test
    fun undoRevertsASmartEditInOneStep() {
        show("- a")
        focusAt(3)
        ime { commitText("\n", 1) }
        assertEquals("- a\n- ", text)
        rule.runOnIdle { controller.state.undoState.undo() }
        assertEquals("- a", text)
    }

    @Test
    fun undoOfASmartEditKeepsTheTypingBeforeIt() {
        show("- a")
        focusAt(3)
        ime {
            commitText("b", 1)
            commitText("\n", 1)
        }
        assertEquals("- ab\n- ", text)
        rule.runOnIdle { controller.state.undoState.undo() }
        assertEquals("- ab", text)
    }

    @Test
    fun pastedLineEndsBecomeNewlines() {
        show("a")
        focusAt(1)
        ime { commitText("\r\nb\rc", 1) }
        assertEquals("a\nb\nc", text)
    }

    @Test
    fun tappingACheckboxWhileEditingKeepsTheCursor() {
        show("Groceries\n- [ ] milk\n- [ ] eggs")
        focusAt(3)
        tap(10)
        rule.runOnIdle {
            assertEquals("Groceries\n- [ ] eggs\n- [x] milk", controller.state.text.toString())
            assertEquals(TextRange(3), controller.state.selection)
        }
    }

    @Test
    fun tappingACheckboxInReadingStateOpensNoKeyboard() {
        show("Groceries\n- [ ] milk")
        tap(10)
        assertEquals("Groceries\n- [x] milk", text)
        rule.onNode(hasSetTextAction()).assertIsNotFocused()
    }
}
