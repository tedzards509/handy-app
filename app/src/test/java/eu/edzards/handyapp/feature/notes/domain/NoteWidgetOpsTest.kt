package eu.edzards.handyapp.feature.notes.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteWidgetOpsTest {
    private fun widget(content: WidgetContent) = NoteWidget(noteId = "n", position = 0, content = content)

    @Test
    fun movedSwapsNeighboursAndIgnoresOutOfRange() {
        assertEquals(listOf(2, 1, 3), listOf(1, 2, 3).moved(1, -1))
        assertEquals(listOf(1, 2, 3), listOf(1, 2, 3).moved(0, -1))
        assertEquals(listOf(1, 2, 3), listOf(1, 2, 3).moved(2, 1))
    }

    @Test
    fun emptyListGetsDefaultTextWidget() {
        assertEquals(WidgetContent.Text(), emptyList<NoteWidget>().withDefault("n").single().content)
    }

    @Test
    fun previewSkipsCheckedAndBlankAndLimitsLines() {
        val widgets = listOf(
            widget(WidgetContent.Text("")),
            widget(WidgetContent.Checklist(listOf(ChecklistItem(text = "milk"), ChecklistItem(text = "eggs", checked = true)))),
            widget(WidgetContent.Text("a\nb")),
        )
        assertEquals("milk\na\nb", widgets.preview())
        assertEquals("milk\na", widgets.preview(maxLines = 2))
    }
}
