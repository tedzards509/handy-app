package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LivePreviewTest {
    /** The text a reader sees on inactive lines: [text] without its hidden ranges. */
    private fun visible(text: String, selection: Selection? = null): String {
        val hidden = parseMarkdown(text).filter { !it.isActive(selection) }.flatMap { hiddenRanges(it, text) }
        return text.filterIndexed { i, _ -> hidden.none { i >= it.start && i < it.end } }
    }

    @Test
    fun inactiveLinesHideMarkers() {
        val text = "# Title\n**b** *i* ~~s~~ `c` \\*\n[link](https://e.com)\n- a\n1. b\n- [ ] t\n> q\n---\n```\ncode\n```"
        assertEquals("Title\nb i s c *\nlink\n- a\n1. b\n- [ ] t\n> q\n---\n\ncode\n", visible(text))
    }

    @Test
    fun activeLinesHideNothing() {
        val text = "# Title\n**b**\n## Sub"
        assertEquals("# Title\nb\nSub", visible(text, Selection(2)))
        assertEquals("Title\n**b**\n## Sub", visible(text, Selection(10, 16)))
    }

    @Test
    fun readingStateHasNoActiveLine() {
        assertEquals("Title", visible("# Title", null))
    }

    @Test
    fun headingMarkersAreLeading() {
        val text = "## Head"
        assertEquals(listOf(HiddenRange(0, 3, leading = true)), hiddenRanges(parseMarkdown(text).single(), text))
    }

    @Test
    fun longUrlsKeepThirtyCharactersAndAnEllipsisCharacter() {
        val long = "http://example.com/a-very-long-path-that-goes-on"
        assertEquals("example.com/a-very-long-path-th", visible(long))
        val span = parseMarkdown(long).single().spans.single()
        assertEquals(long.indexOf("hat-goes"), ellipsisAt(span, long))
        assertEquals("example.com/a", visible("https://www.example.com/a"))
        assertNull(ellipsisAt(parseMarkdown("https://www.example.com/a").single().spans.single(), "https://www.example.com/a"))
        assertEquals(long, visible(long, Selection(0)))
    }

    @Test
    fun cursorLandingInHiddenHeadingMarkersMovesToTheText() {
        val text = "Title\n## Head"
        val lines = parseMarkdown(text)
        for (offset in 6..9) assertEquals(9, snapOutOfHidden(lines, text, offset, null))
        assertEquals(11, snapOutOfHidden(lines, text, 11, null))
        assertEquals(6, snapOutOfHidden(lines, text, 6, Selection(8)))
        assertEquals(9, snapOutOfHidden(lines, text, 6, Selection(2)))
    }

    @Test
    fun cursorInsideHiddenInlineMarkersMovesToTheNearerEdge() {
        val text = "a **b** [link](https://e.com) z"
        val lines = parseMarkdown(text)
        assertEquals(2, snapOutOfHidden(lines, text, 2, null))
        assertEquals(4, snapOutOfHidden(lines, text, 3, null))
        assertEquals(7, snapOutOfHidden(lines, text, 6, null))
        val close = text.indexOf("](")
        assertEquals(close, snapOutOfHidden(lines, text, close + 1, null))
        assertEquals(text.indexOf(" z"), snapOutOfHidden(lines, text, text.indexOf(" z") - 2, null))
    }
}
