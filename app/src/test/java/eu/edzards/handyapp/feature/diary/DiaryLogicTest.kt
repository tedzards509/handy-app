package eu.edzards.handyapp.feature.diary

import eu.edzards.handyapp.feature.diary.domain.DiaryEntry
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import eu.edzards.handyapp.feature.diary.domain.DiaryOption
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import eu.edzards.handyapp.feature.diary.domain.applyFieldEdit
import eu.edzards.handyapp.feature.diary.domain.fieldsForEntry
import eu.edzards.handyapp.feature.diary.domain.followToday
import eu.edzards.handyapp.feature.diary.domain.moveField
import eu.edzards.handyapp.feature.diary.domain.toggleOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DiaryLogicTest {
    private fun field(id: String, pos: Int, archived: Boolean = false) =
        DiaryField(id = id, label = id, type = DiaryFieldType.SCALE, position = pos, archived = archived)

    @Test
    fun archivedFieldShownOnlyWhenEntryHasValue() {
        val fields = listOf(field("a", 0), field("old", 1, archived = true))
        val entry = DiaryEntry(LocalDate.of(2026, 1, 1), listOf(DiaryValue("old", number = 3)))
        assertEquals(listOf("a", "old"), fieldsForEntry(fields, entry).map { it.id })
        assertEquals(listOf("a"), fieldsForEntry(fields, null).map { it.id })
    }

    @Test
    fun labelEditKeepsField() {
        val old = field("a", 0)
        assertEquals(listOf(old.copy(label = "b")), applyFieldEdit(old, "b", old.type, old.options))
    }

    @Test
    fun typeChangeArchivesAndReplaces() {
        val old = field("a", 2)
        val (archived, new) = applyFieldEdit(old, "a", DiaryFieldType.YES_NO, emptyList())
        assertTrue(archived.archived)
        assertEquals("a", new.replacesFieldId)
        assertEquals(2, new.position)
        assertTrue(new.id != old.id)
    }

    @Test
    fun removingOptionReplacesButAddingDoesNot() {
        val o1 = DiaryOption(label = "x")
        val o2 = DiaryOption(label = "y")
        val old = DiaryField(label = "c", type = DiaryFieldType.CHOICE, options = listOf(o1, o2))
        assertEquals(1, applyFieldEdit(old, "c", old.type, old.options + DiaryOption(label = "z")).size)
        assertEquals(2, applyFieldEdit(old, "c", old.type, listOf(o1)).size)
    }

    @Test
    fun moveRewritesChangedPositions() {
        val fields = listOf(field("a", 0), field("b", 1), field("c", 2))
        val changed = moveField(fields, 2, 0)
        assertEquals(mapOf("c" to 0, "a" to 1, "b" to 2), changed.associate { it.id to it.position })
        assertTrue(moveField(fields, 0, 0).isEmpty())
    }

    @Test
    fun viewedDayFollowsTodayOnlyWhenItWasToday() {
        val d = LocalDate.of(2026, 11, 16)
        assertEquals(d.plusDays(1), followToday(d, d, d.plusDays(1)))
        assertEquals(d.minusDays(3), followToday(d.minusDays(3), d, d.plusDays(1)))
    }

    @Test
    fun singleChoiceKeepsOneOptionMultipleChoiceToggles() {
        assertEquals(listOf("b"), toggleOption(DiaryFieldType.SINGLE_CHOICE, listOf("a"), "b"))
        assertEquals(emptyList<String>(), toggleOption(DiaryFieldType.SINGLE_CHOICE, listOf("a"), "a"))
        assertEquals(listOf("a", "b"), toggleOption(DiaryFieldType.CHOICE, listOf("a"), "b"))
        assertEquals(listOf("a"), toggleOption(DiaryFieldType.CHOICE, listOf("a", "b"), "b"))
    }

    @Test
    fun switchingBetweenChoiceTypesArchivesAndReplaces() {
        val o = DiaryOption(label = "x")
        val old = DiaryField(label = "c", type = DiaryFieldType.CHOICE, options = listOf(o))
        val result = applyFieldEdit(old, "c", DiaryFieldType.SINGLE_CHOICE, old.options)
        assertEquals(2, result.size)
        assertEquals(old.id, result[1].replacesFieldId)
    }
}
