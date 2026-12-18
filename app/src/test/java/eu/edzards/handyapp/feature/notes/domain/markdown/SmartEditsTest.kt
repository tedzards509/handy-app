package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartEditsTest {
    /** Mirrors the input transformation: smart rule (or the plain change), then renumbering around it. */
    private fun type(marked: String, typed: String): String {
        val (text, selection) = parseCursor(marked)
        val change = if (typed == "\b") TextEdit(selection.start - 1, selection.start, "") else TextEdit(selection.min, selection.max, typed)
        val changed = text.applyEdits(listOf(change))
        val result = smartEdit(text, selection, change) ?: EditResult(emptyList(), Selection(change.start + change.text.length))
        val edited = changed.applyEdits(result.edits)
        val from = minOf(change.start, result.edits.firstOrNull()?.start ?: change.start)
        val to = maxOf(change.start + change.text.length, result.edits.lastOrNull()?.let { it.start + it.text.length } ?: 0)
        val renumbered = renumber(parseMarkdown(edited), edited, from, to)
        return withCursor(edited.applyEdits(renumbered), result.selection.mappedThrough(renumbered))
    }

    @Test
    fun enterContinuesLists() {
        assertEquals("* a\n* |", type("* a|", "\n"))
        assertEquals("1) a\n2) |", type("1) a|", "\n"))
        assertEquals("- [x] a\n- [ ] |", type("- [x] a|", "\n"))
        assertEquals("    - a\n    - |", type("    - a|", "\n"))
        assertEquals("> a\n> |", type("> a|", "\n"))
    }

    @Test
    fun enterInTheMiddleMovesTextToNewItem() {
        assertEquals("- ab\n- |cd", type("- ab|cd", "\n"))
        assertEquals("- alpha\n- |beta", type("- alpha| beta", "\n"))
        assertEquals("2. alpha\n3. |beta", type("2. alpha|  beta", "\n"))
    }

    @Test
    fun ruleEditsKeepTheUsersChangeInPlace() {
        val result = smartEdit("- a", Selection(3), TextEdit(3, 3, "\n"))!!
        assertEquals(listOf(TextEdit(4, 4, "- ")), result.edits)
        assertEquals(Selection(6), result.selection)
    }

    @Test
    fun replacementsAndCompositionTriggerNothing() {
        assertNull(smartEdit("- a", Selection(3), TextEdit(2, 3, "a\n")))
        assertNull(smartEdit("- ab", Selection(4), TextEdit(2, 4, "abc")))
        assertNull(smartEdit("- ab", Selection(3, 4), TextEdit(3, 4, "\n")))
    }

    @Test
    fun enterOnEmptyNestedItemOutdents() {
        assertEquals("- a\n- |", type("- a\n    - |", "\n"))
    }

    @Test
    fun enterOnEmptyTopLevelItemEndsList() {
        assertEquals("- a\n|", type("- a\n- |", "\n"))
        assertEquals("> a\n|", type("> a\n> |", "\n"))
    }

    @Test
    fun enterBeforeContentInsertsItemAbove() {
        assertEquals("- \n|- a", type("|- a", "\n"))
        assertEquals("1. \n2|. a", type("1|. a", "\n"))
    }

    @Test
    fun enterInCodeBlockKeepsIndent() {
        assertEquals("```\n  x\n  |\n```", type("```\n  x|\n```", "\n"))
    }

    @Test
    fun enterAfterOpeningFenceClosesIt() {
        assertEquals("```kotlin\n|\n```", type("```kotlin|", "\n"))
        assertEquals("```\n|\n```", type("```|\n```", "\n"))
    }

    @Test
    fun enterOnParagraphIsPlain() {
        assertNull(smartEdit("ab", Selection(1), TextEdit(1, 1, "\n")))
    }

    @Test
    fun pasteWithNewlinesTriggersNothing() {
        assertNull(smartEdit("- a", Selection(3), TextEdit(3, 3, "x\ny")))
    }

    @Test
    fun backspaceAtContentStartRemovesMarker() {
        assertEquals("    |a", type("    - |a", "\b"))
        assertEquals("|a", type("- [ ] |a", "\b"))
        assertEquals("|q", type("> |q", "\b"))
        assertEquals("1. a\n|b", type("1. a\n2. |b", "\b"))
    }

    @Test
    fun backspaceElsewhereIsPlain() {
        assertEquals("- |b", type("- a|b", "\b"))
        assertEquals("- a|", type("- a\n|", "\b"))
        assertEquals("a|b", type("a\n|b", "\b"))
    }

    @Test
    fun backspaceAtIndentedTextOutdents() {
        assertEquals("    |a", type("        |a", "\b"))
        assertEquals("|a", type("\t|a", "\b"))
    }

    @Test
    fun spaceAfterBracketsMakesTask() {
        assertEquals("- [ ] |", type("[]|", " "))
        assertEquals("  - [ ] |", type("  [ ]|", " "))
        assertEquals("a[] |", type("a[]|", " "))
    }

    @Test
    fun renumberingOnInsertDeleteAndMove() {
        assertEquals("1. a\n2. b\n3. |\n4. c", type("1. a\n2. b|\n3. c", "\n"))
        val deleted = "1. a\n2. b\n3. c".applyEdits(listOf(TextEdit(5, 10, "")))
        assertEquals("1. a\n2. c", deleted.applyEdits(renumber(parseMarkdown(deleted), deleted, 5, 5)))
        val (text, _) = parseCursor("1. a\n3. c\n2. b")
        assertEquals("1. a\n2. c\n3. b", text.applyEdits(renumber(parseMarkdown(text), text, 5, 9)))
    }

    @Test
    fun renumberingNestedAndStartingAtFive() {
        val text = "5. a\n    1. x\n    5. y\n9. b\n\n1. new\n1. list"
        assertEquals("5. a\n    1. x\n    2. y\n6. b\n\n1. new\n1. list", text.applyEdits(renumber(parseMarkdown(text), text, 0, 25)))
    }

    @Test
    fun renumberWritesOnlyChangedNumbers() {
        val text = "1. a\n2. b\n2. c"
        assertEquals(listOf(TextEdit(10, 11, "3")), renumber(parseMarkdown(text), text, 10, 10))
    }
}
