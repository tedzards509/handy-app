package eu.edzards.handyapp.feature.notes.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "folders", indices = [Index("parentId")])
data class FolderEntity(
    @PrimaryKey val id: String,
    val parentId: String?,
    val name: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "notes", indices = [Index("folderId")])
data class NoteEntity(
    @PrimaryKey val id: String,
    val folderId: String?,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** [type] is the WidgetCodec type key, [payload] the type-specific JSON. */
@Entity(tableName = "note_widgets", indices = [Index("noteId")])
data class NoteWidgetEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val position: Int,
    val type: String,
    val payload: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)
