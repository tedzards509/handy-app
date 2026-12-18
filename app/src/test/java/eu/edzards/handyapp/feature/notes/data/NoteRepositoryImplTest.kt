package eu.edzards.handyapp.feature.notes.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteSummary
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
    private val t2 = t0.plusSeconds(120)
    private val repo = NoteRepositoryImpl(db, Clock.fixed(t0, ZoneOffset.UTC))
    private val later = NoteRepositoryImpl(db, Clock.fixed(t1, ZoneOffset.UTC))
    private val latest = NoteRepositoryImpl(db, Clock.fixed(t2, ZoneOffset.UTC))

    @After
    fun close() = db.close()

    @Test
    fun savingBodyBumpsUpdatedAtOnlyWhenChanged() = runBlocking {
        val note = Note(createdAt = t0)
        repo.createNote(note)
        later.saveBody(note.id, "# Title")
        latest.saveBody(note.id, "# Title")
        val saved = repo.observeNote(note.id).first()!!
        assertEquals("# Title", saved.body)
        assertEquals(t1, saved.updatedAt)
    }

    @Test
    fun listDerivesTitleAndPreviewFromBodyPrefix() = runBlocking {
        val note = Note(createdAt = t0, body = "# Shop\n- [ ] milk\n" + "x".repeat(2000))
        repo.createNote(note)
        val summary = repo.observeNotes(null).first().single()
        assertEquals("Shop", summary.title)
        assertTrue(summary.preview.startsWith("milk\nxxx"))
        assertTrue(summary.preview.length <= 200)
    }

    @Test
    fun movingKeepsBody() = runBlocking {
        val folder = Folder(name = "f")
        val note = Note(createdAt = t0, body = "a")
        repo.saveFolder(folder)
        repo.createNote(note)
        repo.moveNote(note.id, folder.id)
        assertEquals(listOf(NoteSummary(note.id, folder.id, "a", "")), repo.observeNotes(folder.id).first())
    }

    @Test
    fun deletingFolderDeletesSubtree() = runBlocking {
        val outer = Folder(name = "outer")
        val inner = Folder(parentId = outer.id, name = "inner")
        val note = Note(folderId = inner.id, createdAt = t0)
        repo.saveFolder(outer)
        repo.saveFolder(inner)
        repo.createNote(note)
        later.deleteFolder(outer.id)
        assertTrue(repo.observeFolders(null).first().isEmpty())
        assertTrue(repo.observeFolders(outer.id).first().isEmpty())
        assertTrue(repo.observeNotes(inner.id).first().isEmpty())
        val noteUpdatedAt = db.openHelper.readableDatabase.query("SELECT updatedAt FROM notes").use { it.moveToFirst(); it.getLong(0) }
        assertEquals(t1.toEpochMilli(), noteUpdatedAt)
    }
}
