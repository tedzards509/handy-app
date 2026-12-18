package eu.edzards.handyapp.feature.notes.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChecklistsTest {
    private fun sort(marked: String, line: Int = 0): String {
        val (text, selection) = parseCursor(marked)
        return sortChecklist(parseMarkdown(text), text, line, selection)?.applyTo(text) ?: marked
    }

    private fun toggle(text: String, line: Int) = text.applyEdits(listOf(toggleTask(parseMarkdown(text), line)))

    @Test
    fun checkedItemSinksToTopOfCheckedGroup() {
        val checked = toggle("- [ ] a\n- [ ] b\n- [x] c", 0)
        assertEquals("- [ ] b\n- [x] a\n- [x] c|", sort("$checked|"))
    }

    @Test
    fun uncheckedItemGoesToEndOfUncheckedGroup() {
        val unchecked = toggle("- [ ] a\n- [x] b\n- [x] c", 2)
        assertEquals("- [ ] a\n- [ ] c\n- [x] b", sort(unchecked).replace("|", ""))
    }

    @Test
    fun nestedChildrenMoveWithTheirItem() {
        val text = "- [x] a\n    note\n    - [ ] sub\n- [ ] b\nafter|"
        assertEquals("- [ ] b\n- [x] a\n    note\n    - [ ] sub\nafter|", sort(text))
    }

    @Test
    fun severalTogglesSettleInOneMove() {
        val text = toggle(toggle("- [ ] a\n- [ ] b\n- [ ] c", 0), 1)
        val result = sortChecklist(parseMarkdown(text), text, 2, Selection(0))!!
        assertEquals(1, result.edits.size)
        assertEquals("- [ ] c\n- [x] a\n- [x] b", text.applyEdits(result.edits))
    }

    @Test
    fun cursorFollowsMovedItem() {
        assertEquals("- [ ] b\n- [x] a|b", sort("- [x] a|b\n- [ ] b"))
    }

    @Test
    fun sortedListIsLeftAlone() {
        assertNull(sortChecklist(parseMarkdown("- [ ] a\n- [x] b"), "- [ ] a\n- [x] b", 0, Selection(0)))
    }

    @Test
    fun checklistEndsAtBlankLineOrOtherIndent() {
        val lines = parseMarkdown("- [ ] a\n- [ ] b\n\n- [ ] c\n    - [ ] d")
        assertEquals(listOf(0, 1), checklistAt(lines, 1)!!.map { it.first })
        assertEquals(listOf(3), checklistAt(lines, 3)!!.map { it.first })
        assertEquals(listOf(4), checklistAt(lines, 4)!!.map { it.first })
        assertEquals(listOf(0, 3, 4), checklistStarts(lines))
        assertNull(checklistAt(lines, 2))
    }

    @Test
    fun checklistActions() {
        val text = "x\n- [x] a\n- [ ] b\n- [x] c\n- [ ] d\ny"
        val lines = parseMarkdown(text)
        assertEquals("x\n- [ ] b\n- [ ] d\n- [ ] a\n- [ ] c\ny", text.applyEdits(uncheckAll(lines, text, 1, Selection(0))!!.edits))
        assertEquals("x\n- [ ] b\n- [ ] d\ny", text.applyEdits(deleteChecked(lines, text, 1, Selection(0))!!.edits))
        assertEquals("x\ny", text.applyEdits(deleteChecklist(lines, text, 1, Selection(0))!!.edits))
        assertEquals("x", "x\n- [ ] a".applyEdits(deleteChecklist(parseMarkdown("x\n- [ ] a"), "x\n- [ ] a", 1, Selection(0))!!.edits))
    }
}
