package eu.edzards.handyapp.feature.activities.domain

import kotlinx.coroutines.flow.Flow

interface ActivityRepository {
    fun observeLists(): Flow<List<ActivityList>>
    fun observeList(id: String): Flow<ActivityList?>
    suspend fun saveList(list: ActivityList)

    /** Also deletes the list's ideas. */
    suspend fun deleteList(id: String)

    fun observeIdeas(listId: String): Flow<List<ActivityIdea>>
    fun observeAllIdeas(): Flow<List<ActivityIdea>>
    suspend fun ideasForCategory(categoryId: String): List<ActivityIdea>
    suspend fun saveIdea(idea: ActivityIdea)
    suspend fun deleteIdea(id: String)
}
