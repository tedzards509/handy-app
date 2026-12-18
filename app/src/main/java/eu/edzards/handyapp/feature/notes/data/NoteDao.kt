package eu.edzards.handyapp.feature.notes.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A note row for the browser: [body] holds only its first 600 characters. */
data class NoteHeadRow(val id: String, val folderId: String?, val body: String)

@Dao
interface NoteDao {
    @Query("SELECT * FROM folders WHERE deleted = 0 AND parentId IS :parentId ORDER BY name COLLATE NOCASE")
    fun observeFolders(parentId: String?): Flow<List<FolderEntity>>

    @Query("SELECT id, folderId, substr(body, 1, 600) AS body FROM notes WHERE deleted = 0 AND folderId IS :folderId ORDER BY updatedAt DESC")
    fun observeNotes(folderId: String?): Flow<List<NoteHeadRow>>

    @Query("SELECT * FROM notes WHERE deleted = 0 AND id = :id")
    fun observeNote(id: String): Flow<NoteEntity?>

    @Query("SELECT id FROM folders WHERE deleted = 0 AND parentId = :parentId")
    suspend fun folderIds(parentId: String): List<String>

    @Query("SELECT id FROM notes WHERE deleted = 0 AND folderId = :folderId")
    suspend fun noteIds(folderId: String): List<String>

    @Upsert
    suspend fun upsertFolder(folder: FolderEntity)

    @Upsert
    suspend fun upsertNote(note: NoteEntity)

    @Query("UPDATE notes SET body = :body, updatedAt = :now WHERE id = :id AND deleted = 0 AND body != :body")
    suspend fun saveBody(id: String, body: String, now: Long)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now WHERE id = :id")
    suspend fun moveNote(id: String, folderId: String?, now: Long)

    @Query("UPDATE folders SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteFolder(id: String, now: Long)

    @Query("UPDATE notes SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteNote(id: String, now: Long)
}
