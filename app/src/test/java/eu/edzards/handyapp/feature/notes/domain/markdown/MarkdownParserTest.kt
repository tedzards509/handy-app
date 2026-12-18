package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    private fun kinds(text: String) = parseMarkdown(text).map { it.kind }

    private fun spans(text: String) = parseMarkdown(text).single().spans.map { it.type to text.substring(it.contentStart, it.contentEnd) }

    @Test
    fun classifiesLineKinds() {
        assertEquals(
            listOf(
                LineKind.Heading(1), LineKind.Heading(2), LineKind.Heading(3), LineKind.Paragraph,
                LineKind.Bullet('-'), LineKind.Bullet('*'), LineKind.Bullet('+'),
                LineKind.Ordered(1, '.'), LineKind.Ordered(12, ')'),
                LineKind.Task(false), LineKind.Task(true), LineKind.Quote, LineKind.Rule, LineKind.Blank, LineKind.Paragraph,
            ),
            kinds("# a\n## b\n### c\n#### d\n- a\n* b\n+ c\n1. a\n12) b\n- [ ] t\n- [x] done\n> q\n---\n   \nplain"),
        )
    }

    @Test
    fun markerAndContentRanges() {
        val line = parseMarkdown("    - [x] item").single()
        assertEquals(1, line.indent)
        assertEquals(4, line.markerStart)
        assertEquals(10, line.contentStart)
        val heading = parseMarkdown("## Title").single()
        assertEquals(3, heading.contentStart)
    }

    @Test
    fun nestedListsUseFourColumnLevels() {
        val lines = parseMarkdown("- a\n    - b\n\t- c\n        1. d\n  - e")
        assertEquals(listOf(0, 1, 1, 2, 0), lines.map { it.indent })
        assertTrue(lines.all { it.kind.isList })
    }

    @Test
    fun codeFencesIncludingUnclosed() {
        assertEquals(
            listOf(LineKind.FenceOpen, LineKind.CodeLine, LineKind.CodeLine, LineKind.FenceClose, LineKind.Bullet('-')),
            kinds("```kotlin\n- not a list\n**x**\n```\n- list"),
        )
        assertEquals(listOf(LineKind.Paragraph, LineKind.FenceOpen, LineKind.CodeLine, LineKind.CodeLine), kinds("a\n```\n# x\n- y"))
        assertTrue(parseMarkdown("```\n**x**\n```").all { it.spans.isEmpty() })
    }

    @Test
    fun inlineSpans() {
        assertEquals(listOf(InlineType.Bold to "b", InlineType.Bold to "c"), spans("a **b** __c__"))
        assertEquals(listOf(InlineType.Italic to "i", InlineType.Italic to "j"), spans("*i* _j_"))
        assertEquals(listOf(InlineType.Strike to "s"), spans("~~s~~"))
        assertEquals(listOf(InlineType.Code to "a **b**"), spans("`a **b**`"))
        assertEquals(listOf(InlineType.Bold to "x *y*", InlineType.Italic to "y"), spans("**x *y***"))
        assertEquals(listOf(InlineType.Link to "text"), spans("[text](https://e.com)"))
        assertEquals("https://e.com", parseMarkdown("[text](https://e.com)").single().spans.single().url)
    }

    @Test
    fun snakeCaseIsNotItalic() {
        assertEquals(emptyList<Any>(), spans("snake_case_name"))
    }

    @Test
    fun escapes() {
        assertEquals(listOf(InlineType.Escape to "*"), spans("\\*not italic*"))
    }

    @Test
    fun bareUrlsAndEmails() {
        val text = "see https://e.com/a_(b). or www.x.org, http://y.io! mail me@x.de; file.txt"
        val spans = parseMarkdown(text).single().spans
        assertEquals(
            listOf("https://e.com/a_(b)", "www.x.org", "http://y.io", "me@x.de"),
            spans.map { text.substring(it.start, it.end) },
        )
        assertEquals(listOf("https://e.com/a_(b)", "https://www.x.org", "http://y.io", "mailto:me@x.de"), spans.map { it.url })
        assertEquals("https://e.com/x", parseMarkdown("(https://e.com/x)").single().spans.single().url)
    }

    @Test
    fun nothingDetectedInInlineCode() {
        assertEquals(listOf(InlineType.Code), parseMarkdown("`https://e.com *x*`").single().spans.map { it.type })
    }

    @Test
    fun cacheReturnsSameResultForSameText() {
        val cache = MarkdownCache()
        val first = cache.parse(StringBuilder("# a"))
        assertTrue(first === cache.parse("# a"))
    }
}
