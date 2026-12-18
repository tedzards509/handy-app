package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteTextTest {
    @Test
    fun titleIsFirstNonBlankLineWithoutMarkers() {
        assertEquals(NoteHeading("Shopping list", "milk\nbread"), noteHeading("\n  \n# Shopping **list**\n- [ ] milk\n\n- bread"))
        assertEquals("first", noteHeading("- [x] first\n- second").title)
        assertEquals("see link", noteHeading("1. see [link](https://e.com)").title)
        assertEquals("", noteHeading("  \n").title)
    }

    @Test
    fun previewIsCappedAtAbout200Characters() {
        val body = "t\n" + "word ".repeat(100)
        assertTrue(noteHeading(body).preview.length <= 200)
    }

    private fun preview(text: String) = parseMarkdown(text).sumOf { hiddenRanges(it, text).size }

    @Test
    fun parsingAndPreviewOfA50kNoteIsFast() {
        val line = "- [ ] **bold** and *italic* with https://example.com/some/long/path and `code` text\n"
        val text = buildString { while (length < 50_000) append(line) }
        repeat(5) { preview(text) }
        val start = System.nanoTime()
        repeat(10) { preview(text) }
        val millis = (System.nanoTime() - start) / 10 / 1_000_000
        assertTrue("took $millis ms", millis < 30)
    }
}
