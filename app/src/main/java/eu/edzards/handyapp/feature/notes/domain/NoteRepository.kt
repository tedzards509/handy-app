package eu.edzards.handyapp.feature.notes.domain

import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun observeFolders(parentId: String?): Flow<List<Folder>>
    fun observeNotes(folderId: String?): Flow<List<Note>>
    fun observeNote(id: String): Flow<Note?>
    fun observeWidgets(noteId: String): Flow<List<NoteWidget>>

    suspend fun saveFolder(folder: Folder)

    /** Also deletes the folder's subfolders, notes and widgets. */
    suspend fun deleteFolder(id: String)
    suspend fun saveNote(note: Note)

    /** Also deletes the note's widgets. */
    suspend fun deleteNote(id: String)

    /** Replaces the note's widgets: positions follow list order, widgets not in the list are deleted. */
    suspend fun saveWidgets(noteId: String, widgets: List<NoteWidget>)
}
