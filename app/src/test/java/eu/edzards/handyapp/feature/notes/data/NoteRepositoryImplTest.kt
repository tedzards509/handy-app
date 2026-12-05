package eu.edzards.handyapp.feature.notes.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class NoteRepositoryImplTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    private val t0 = Instant.parse("2026-01-01T00:00:00Z")
    private val t1 = t0.plusSeconds(60)
    private val repo = NoteRepositoryImpl(db, Clock.fixed(t0, ZoneOffset.UTC))
    private val later = NoteRepositoryImpl(db, Clock.fixed(t1, ZoneOffset.UTC))

    @After
    fun close() = db.close()

    @Test
    fun savingWidgetsBumpsNoteUpdatedAt() = runBlocking {
        val note = Note(createdAt = t0)
        repo.saveNote(note)
        later.saveWidgets(note.id, listOf(NoteWidget(noteId = note.id, position = 0, content = WidgetContent.Text("x"))))
        assertEquals(t1, repo.observeNote(note.id).first()!!.updatedAt)
    }

    @Test
    fun deletingFolderDeletesSubtreeWithWidgets() = runBlocking {
        val outer = Folder(name = "outer")
        val inner = Folder(parentId = outer.id, name = "inner")
        val note = Note(folderId = inner.id, createdAt = t0)
        repo.saveFolder(outer)
        repo.saveFolder(inner)
        repo.saveNote(note)
        repo.saveWidgets(note.id, listOf(NoteWidget(noteId = note.id, position = 0, content = WidgetContent.Text("x"))))
        later.deleteFolder(outer.id)
        assertTrue(repo.observeFolders(null).first().isEmpty())
        assertTrue(repo.observeFolders(outer.id).first().isEmpty())
        assertTrue(repo.observeNotes(inner.id).first().isEmpty())
        assertTrue(repo.observeWidgets(note.id).first().isEmpty())
        val widgetUpdatedAt = db.openHelper.readableDatabase.query("SELECT updatedAt FROM note_widgets").use { it.moveToFirst(); it.getLong(0) }
        assertEquals(t1.toEpochMilli(), widgetUpdatedAt)
    }

    @Test
    fun deletingNoteDeletesWidgets() = runBlocking {
        val note = Note(createdAt = t0)
        repo.saveNote(note)
        repo.saveWidgets(note.id, listOf(NoteWidget(noteId = note.id, position = 0, content = WidgetContent.Text("x"))))
        repo.deleteNote(note.id)
        assertTrue(repo.observeWidgets(note.id).first().isEmpty())
    }
}
