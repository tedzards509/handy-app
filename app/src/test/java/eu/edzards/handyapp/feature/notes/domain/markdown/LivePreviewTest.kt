package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePreviewTest {
    private fun shown(text: String, selection: Selection? = null) =
        text.applyEdits(livePreview(parseMarkdown(text), text, selection).replacements)

    @Test
    fun inactiveLinesHideMarkers() {
        val text = "# Title\n**b** *i* ~~s~~ `c` \\*\n[link](https://e.com)\n- a\n1. b\n- [ ] t\n> q\n---\n```\ncode\n```"
        assertEquals("Title\nb i s c *\nlink\n- a\n1. b\n- [ ] t\n> q\n---\n\ncode\n", shown(text))
    }

    @Test
    fun activeLineShowsRawMarkdown() {
        val text = "# Title\n**b**\n## Sub"
        assertEquals("# Title\nb\nSub", shown(text, Selection(2)))
        assertEquals("Title\n**b**\n## Sub", shown(text, Selection(10, 16)))
    }

    @Test
    fun readingStateHasNoActiveLine() {
        assertEquals("Title", shown("# Title", null))
    }

    @Test
    fun shortensLongUrls() {
        assertEquals("example.com/a", shown("https://www.example.com/a"))
        assertEquals("example.com/a-very-long-path-t…", shown("http://example.com/a-very-long-path-that-goes-on"))
        assertEquals("https://example.com/a-very-long-path-that-goes-on", shown("https://example.com/a-very-long-path-that-goes-on", Selection(0)))
    }

    @Test
    fun displayMapConvertsBothWays() {
        val text = "# Head\nsee https://example.com/a-very-long-path-that-goes-on end\n[link](https://e.com) x"
        val map = livePreview(parseMarkdown(text), text, null)
        val shown = text.applyEdits(map.replacements)
        assertEquals("Head\nsee example.com/a-very-long-path-t… end\nlink x", shown)

        // a tap on the heading start lands after the hidden "# "
        assertEquals(2, map.toStored(0))
        assertEquals(0, map.toDisplayed(2))

        // a tap inside the shortened URL lands inside the stored URL
        val urlStart = text.indexOf("https")
        val urlEnd = text.indexOf(" end")
        val tap = shown.indexOf("long")
        assertTrue(map.toStored(tap) in urlStart until urlEnd)
        assertEquals(shown.indexOf(" end"), map.toDisplayed(urlEnd))

        // a tap on link text whose syntax is hidden lands on the text
        val linkText = shown.indexOf("link")
        assertEquals(text.indexOf("link"), map.toStored(linkText))
        assertEquals(linkText, map.toDisplayed(text.indexOf("link")))
        assertEquals(text.indexOf(" x"), map.toStored(shown.indexOf(" x")))
    }
}
