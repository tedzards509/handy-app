package eu.edzards.handyapp.feature.notes.domain

import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeFolders(parentId: String?): Flow<List<Folder>>

    /** Most recently changed first. */
    fun observeNotes(folderId: String?): Flow<List<NoteSummary>>
    fun observeNote(id: String): Flow<Note?>

    suspend fun saveFolder(folder: Folder)

    /** Also deletes the folder's subfolders and notes. */
    suspend fun deleteFolder(id: String)
    suspend fun createNote(note: Note)

    /** Bumps updatedAt only when [body] differs from the stored body. */
    suspend fun saveBody(id: String, body: String)
    suspend fun moveNote(id: String, folderId: String?)
    suspend fun deleteNote(id: String)
}
