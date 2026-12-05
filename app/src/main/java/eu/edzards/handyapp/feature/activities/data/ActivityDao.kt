package eu.edzards.handyapp.feature.activities.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity_lists WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeLists(): Flow<List<ActivityListEntity>>

    @Query("SELECT * FROM activity_lists WHERE deleted = 0 AND id = :id")
    fun observeList(id: String): Flow<ActivityListEntity?>

    @Upsert
    suspend fun upsertList(list: ActivityListEntity)

    @Query("UPDATE activity_lists SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteList(id: String, now: Long)

    @Query("UPDATE activity_ideas SET deleted = 1, updatedAt = :now WHERE listId = :listId AND deleted = 0")
    suspend fun deleteIdeas(listId: String, now: Long)

    @Query("SELECT * FROM activity_ideas WHERE deleted = 0 AND listId = :listId ORDER BY motivation DESC, title")
    fun observeIdeas(listId: String): Flow<List<ActivityIdeaEntity>>

    @Query("SELECT * FROM activity_ideas WHERE deleted = 0 ORDER BY motivation DESC, title")
    fun observeAllIdeas(): Flow<List<ActivityIdeaEntity>>

    @Query(
        """SELECT i.* FROM activity_ideas i JOIN activity_lists l ON l.id = i.listId
        WHERE i.deleted = 0 AND l.deleted = 0 AND l.categoryId = :categoryId ORDER BY i.motivation DESC""",
    )
    suspend fun ideasForCategory(categoryId: String): List<ActivityIdeaEntity>

    @Upsert
    suspend fun upsertIdea(idea: ActivityIdeaEntity)

    @Query("UPDATE activity_ideas SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteIdea(id: String, now: Long)
}
