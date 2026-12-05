package eu.edzards.handyapp.feature.notes.data

import androidx.room.withTransaction
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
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

    override fun observeWidgets(noteId: String) =
        dao.observeWidgets(noteId).map { list -> list.map { it.toDomain() } }

    override suspend fun saveFolder(folder: Folder) =
        dao.upsertFolder(FolderEntity(folder.id, folder.parentId, folder.name, clock.millis()))

    override suspend fun deleteFolder(id: String) {
        val now = clock.millis()
        db.withTransaction { deleteTree(id, now) }
    }

    private suspend fun deleteTree(folderId: String, now: Long) {
        dao.folderIds(folderId).forEach { deleteTree(it, now) }
        dao.noteIds(folderId).forEach { deleteNoteRows(it, now) }
        dao.deleteFolder(folderId, now)
    }

    override suspend fun saveNote(note: Note) = dao.upsertNote(
        NoteEntity(note.id, note.folderId, note.title, note.createdAt.toEpochMilli(), clock.millis()),
    )

    override suspend fun deleteNote(id: String) {
        val now = clock.millis()
        db.withTransaction { deleteNoteRows(id, now) }
    }

    private suspend fun deleteNoteRows(id: String, now: Long) {
        dao.deleteWidgets(id, now)
        dao.deleteNote(id, now)
    }

    override suspend fun saveWidgets(noteId: String, widgets: List<NoteWidget>) {
        val now = clock.millis()
        db.withTransaction {
            dao.deleteWidgetsExcept(noteId, widgets.map { it.id }, now)
            dao.upsertWidgets(
                widgets.mapIndexed { index, widget ->
                    val (type, payload) = WidgetCodec.encode(widget.content)
                    NoteWidgetEntity(widget.id, noteId, index, type, payload, now)
                },
            )
            dao.touchNote(noteId, now)
        }
    }
}

private fun FolderEntity.toDomain() = Folder(id, parentId, name)

private fun NoteEntity.toDomain() =
    Note(id, folderId, title, Instant.ofEpochMilli(createdAt), Instant.ofEpochMilli(updatedAt))

private fun NoteWidgetEntity.toDomain() = NoteWidget(id, noteId, position, WidgetCodec.decode(type, payload))
