package eu.edzards.handyapp.feature.notes.data

import androidx.room.withTransaction
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.NoteSummary
import eu.edzards.handyapp.feature.notes.domain.markdown.noteHeading
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant

class NoteRepositoryImpl(private val db: AppDatabase, private val clock: Clock) : NoteRepository {
    private val dao = db.noteDao()

    override fun observeFolders(parentId: String?) =
        dao.observeFolders(parentId).map { list -> list.map { it.toDomain() } }

    override fun observeNotes(folderId: String?) =
        dao.observeNotes(folderId).map { list -> list.map { it.toDomain() } }

    override fun observeNote(id: String): Flow<Note?> = dao.observeNote(id).map { it?.toDomain() }

    override suspend fun saveFolder(folder: Folder) =
        dao.upsertFolder(FolderEntity(folder.id, folder.parentId, folder.name, clock.millis()))

    override suspend fun deleteFolder(id: String) {
        val now = clock.millis()
        db.withTransaction { deleteTree(id, now) }
    }

    private suspend fun deleteTree(folderId: String, now: Long) {
        dao.folderIds(folderId).forEach { deleteTree(it, now) }
        dao.noteIds(folderId).forEach { dao.deleteNote(it, now) }
        dao.deleteFolder(folderId, now)
    }

    override suspend fun createNote(note: Note) =
        dao.upsertNote(NoteEntity(note.id, note.folderId, note.body, note.createdAt.toEpochMilli(), clock.millis()))

    override suspend fun saveBody(id: String, body: String) = dao.saveBody(id, body, clock.millis())

    override suspend fun moveNote(id: String, folderId: String?) = dao.moveNote(id, folderId, clock.millis())

    override suspend fun deleteNote(id: String) = dao.deleteNote(id, clock.millis())
}

private fun FolderEntity.toDomain() = Folder(id, parentId, name)

private fun NoteEntity.toDomain() =
    Note(id, folderId, body, Instant.ofEpochMilli(createdAt), Instant.ofEpochMilli(updatedAt))

private fun NoteHeadRow.toDomain() = noteHeading(body).let { NoteSummary(id, folderId, it.title, it.preview) }
