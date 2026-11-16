package eu.edzards.handyapp.feature.activities.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "activity_lists", indices = [Index("categoryId")])
data class ActivityListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val categoryId: String?,
    val scratchpad: String,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "activity_ideas", indices = [Index("listId")])
data class ActivityIdeaEntity(
    @PrimaryKey val id: String,
    val listId: String,
    val title: String,
    val description: String,
    val motivation: Int,
    val updatedAt: Long,
    val deleted: Boolean = false,
)
