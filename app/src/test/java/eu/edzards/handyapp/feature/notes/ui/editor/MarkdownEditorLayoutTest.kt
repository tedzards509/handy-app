package eu.edzards.handyapp.feature.notes.ui.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/** Measures the field's real text layout (native graphics): styles only, so one stored line is one layout line. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MarkdownEditorLayoutTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var controller: EditorController

    private fun show(text: String) {
        val state = TextFieldState(text)
        rule.setContent {
            val scope = rememberCoroutineScope()
            controller = remember { EditorController(state, scope) }
            MarkdownEditor(controller, remember { FocusRequester() }, onEditLink = {}, onItemsDeleted = {})
        }
    }

    private fun layout(): TextLayoutResult = rule.runOnIdle { controller.layout!!()!! }

    private fun editAt(cursor: Int) {
        rule.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.RequestFocus)
        rule.runOnIdle { controller.state.edit { selection = TextRange(cursor) } }
    }

    private fun TextLayoutResult.height(line: Int) = getLineBottom(line) - getLineTop(line)

    private fun TextLayoutResult.width(start: Int, end: Int) = getHorizontalPosition(end, true) - getHorizontalPosition(start, true)

    private val everyElement = "# Title\n## Sub\n### Small\nbody **b** *i* ~~s~~ `c` \\*\n[l](https://e.com)\n" +
        "https://example.com/a-very-long-path-that-goes-on\n- a\n    1. b\n- [ ] t\n- [x] u\n> q\n---\n```\ncode\n```\n\nend\n"

    @Test
    fun everyStoredLineIsOneLayoutLine() {
        show(everyElement)
        val lines = everyElement.count { it == '\n' } + 1
        assertEquals(lines, layout().lineCount)
        for (cursor in listOf(0, 9, everyElement.indexOf("```"), everyElement.indexOf("code"), everyElement.length)) {
            editAt(cursor)
            assertEquals("cursor $cursor", lines, layout().lineCount)
        }
    }

    @Test
    fun headingsAreSpacedByLevelAndTheTitleIsSpaced() {
        show("Title\nbody\n# A\n## B\n### C\nend\nlast")
        val layout = layout()
        val heights = (0..5).map { layout.height(it) }
        val (title, body, h1, h2, h3) = heights
        assertTrue("$heights", title > body && h1 > h2 && h2 > h3 && h3 > body)
        assertEquals(body, heights[5], 0.5f)
        // the extra room of a heading line is mostly above its text, so it separates it from the line before
        assertTrue(layout.getLineBaseline(2) - layout.getLineTop(2) > layout.getLineBottom(2) - layout.getLineBaseline(2))
    }

    @Test
    fun hiddenMarkersTakeNoRoom() {
        val text = "Title\n## Head\n**b** x\n[t](https://e.com) y\n\\*z\nhttps://www.example.com/a-very-long-path-that-goes-on"
        show(text)
        val layout = layout()
        val head = text.indexOf("Head")
        assertEquals(0f, layout.getHorizontalPosition(head, true), 0.5f)
        assertEquals(0f, layout.width(head - 3, head), 0.5f)
        assertEquals(0f, layout.width(text.indexOf("**b"), text.indexOf("b**")), 0.5f)
        assertEquals(0f, layout.width(text.indexOf("](https"), text.indexOf(" y")), 0.5f)
        assertEquals(0f, layout.width(text.indexOf("\\*"), text.indexOf("*z")), 0.5f)
        val url = text.indexOf("https://www")
        assertEquals(0f, layout.width(url, url + 12), 0.5f)
        val ellipsis = url + 12 + 30
        assertTrue(layout.width(ellipsis, ellipsis + 1) > 1f)
        assertEquals(0f, layout.width(ellipsis + 1, text.length), 0.5f)
    }

    @Test
    fun theActiveLineShowsItsMarkers() {
        val text = "Title\n## Head"
        show(text)
        editAt(text.length)
        assertTrue(layout().getHorizontalPosition(text.indexOf("Head"), true) > 5f)
    }
}
