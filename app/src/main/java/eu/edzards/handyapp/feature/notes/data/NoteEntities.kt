package eu.edzards.handyapp.feature.notes.data

import androidx.room.ColumnInfo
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
    @ColumnInfo(defaultValue = "") val body: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
)
