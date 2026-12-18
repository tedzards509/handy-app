package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    private fun run(marked: String, action: (List<MarkdownLine>, String, Selection) -> EditResult): String {
        val (text, selection) = parseCursor(marked)
        return action(parseMarkdown(text), text, selection).applyTo(text)
    }

    private fun line(marked: String, format: LineFormat) = run(marked) { lines, _, sel -> toggleLine(lines, sel, format) }

    private fun inline(marked: String, format: Inline) = run(marked) { lines, _, sel -> toggleInline(lines, sel, format) }

    private fun active(marked: String): Set<Format> {
        val (text, selection) = parseCursor(marked)
        return activeFormats(parseMarkdown(text), selection)
    }

    @Test
    fun lineButtonsToggleAndReplaceMarkers() {
        assertEquals("- [ ] a|b", line("a|b", LineFormat.Task))
        assertEquals("- [ ] a|b", line("- a|b", LineFormat.Task))
        assertEquals("    a|b", line("    - a|b", LineFormat.Bullet))
        assertEquals("> |", line("|", LineFormat.Quote))
        assertEquals("- [ ] |a\n- [ ] b|", line("|a\n- b|", LineFormat.Task))
        assertEquals("1. |a\n\n2. b|", line("|a\n\nb|", LineFormat.Numbered))
        assertEquals("- |a", line("## |a", LineFormat.Bullet))
    }

    @Test
    fun headingCycles() {
        val cycle = { m: String -> run(m) { lines, _, sel -> cycleHeading(lines, sel) } }
        assertEquals("# a|", cycle("a|"))
        assertEquals("## a|", cycle("# a|"))
        assertEquals("### a|", cycle("## a|"))
        assertEquals("a|", cycle("### a|"))
    }

    @Test
    fun indentAndOutdent() {
        assertEquals("    - |a\n    - b|", run("- |a\n- b|") { lines, _, sel -> indent(lines, sel) })
        assertEquals("- |a\n  - b|", run("    - |a\n      - b|") { lines, text, sel -> outdent(lines, text, sel) })
    }

    @Test
    fun inlineButtons() {
        assertEquals("a**|**", inline("a|", Inline.Bold))
        assertEquals("**ab**|", inline("**a|b**", Inline.Bold))
        assertEquals("x *|ab|* y", inline("x |ab| y", Inline.Italic))
        assertEquals("x |ab| y", inline("x |~~ab~~| y", Inline.Strike))
        assertEquals("x |ab| y", inline("x `|ab|` y", Inline.Code))
    }

    @Test
    fun activeStates() {
        assertEquals(setOf(Format.Task, Format.Bold), active("- [ ] **a|b**"))
        assertEquals(setOf(Format.Numbered), active("1. |a\n2. b|"))
        assertEquals(emptySet<Format>(), active("1. |a\n- b|"))
        assertEquals(setOf(Format.Heading, Format.Italic), active("# *x|*"))
    }

    @Test
    fun linksAndCodeBlocks() {
        assertEquals("go [here](https://e.com)|", run("go |here|") { _, text, sel -> insertLink(text, sel, "", "https://e.com") })
        assertEquals("[t](u)|", run("|") { _, text, sel -> insertLink(text, sel, "t", "u") })
        val text = "a https://e.com b [t](u)"
        val spans = parseMarkdown(text).single().spans
        assertEquals("a [site](https://e.com) b [t](u)", text.applyEdits(listOf(editLink(spans[0], "site", "https://e.com"))))
        assertEquals("a https://e.com b t", text.applyEdits(listOf(removeLink(text, spans[1]))))
        assertEquals("```\n|\n```", run("|") { lines, _, sel -> codeBlock(lines, sel) })
        assertEquals("```\n|a\nb|\n```", run("|a\nb|") { lines, _, sel -> codeBlock(lines, sel) })
    }
}
