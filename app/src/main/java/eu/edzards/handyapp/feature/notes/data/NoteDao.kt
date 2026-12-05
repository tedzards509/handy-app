package eu.edzards.handyapp.feature.notes.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM folders WHERE deleted = 0 AND parentId IS :parentId ORDER BY name COLLATE NOCASE")
    fun observeFolders(parentId: String?): Flow<List<FolderEntity>>

    @Query("SELECT * FROM notes WHERE deleted = 0 AND folderId IS :folderId ORDER BY updatedAt DESC")
    fun observeNotes(folderId: String?): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deleted = 0 AND id = :id")
    fun observeNote(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM note_widgets WHERE deleted = 0 AND noteId = :noteId ORDER BY position")
    fun observeWidgets(noteId: String): Flow<List<NoteWidgetEntity>>

    @Query("SELECT id FROM folders WHERE deleted = 0 AND parentId = :parentId")
    suspend fun folderIds(parentId: String): List<String>

    @Query("SELECT id FROM notes WHERE deleted = 0 AND folderId = :folderId")
    suspend fun noteIds(folderId: String): List<String>

    @Upsert
    suspend fun upsertFolder(folder: FolderEntity)

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Upsert
    suspend fun upsertWidgets(widgets: List<NoteWidgetEntity>)

    @Query("UPDATE folders SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteFolder(id: String, now: Long)

    @Query("UPDATE notes SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteNote(id: String, now: Long)

    @Query("UPDATE notes SET updatedAt = :now WHERE id = :id")
    suspend fun touchNote(id: String, now: Long)

    @Query("UPDATE note_widgets SET deleted = 1, updatedAt = :now WHERE noteId = :noteId AND deleted = 0")
    suspend fun deleteWidgets(noteId: String, now: Long)

    @Query("UPDATE note_widgets SET deleted = 1, updatedAt = :now WHERE noteId = :noteId AND deleted = 0 AND id NOT IN (:keepIds)")
    suspend fun deleteWidgetsExcept(noteId: String, keepIds: List<String>, now: Long)
}
