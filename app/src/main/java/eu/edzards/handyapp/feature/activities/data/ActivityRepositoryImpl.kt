package eu.edzards.handyapp.feature.activities.data

import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import kotlinx.coroutines.flow.map
import java.time.Clock

class ActivityRepositoryImpl(db: AppDatabase, private val clock: Clock) : ActivityRepository {
    private val dao = db.activityDao()

    override fun observeLists() = dao.observeLists().map { list -> list.map { it.toDomain() } }

    override fun observeList(id: String) = dao.observeList(id).map { it?.toDomain() }

    override suspend fun saveList(list: ActivityList) = dao.upsertList(
        ActivityListEntity(list.id, list.name, list.categoryId, list.scratchpad, clock.millis()),
    )

    override suspend fun deleteList(id: String) = dao.deleteList(id, clock.millis())

    override fun observeIdeas(listId: String) = dao.observeIdeas(listId).map { list -> list.map { it.toDomain() } }

    override suspend fun ideasForCategory(categoryId: String) = dao.ideasForCategory(categoryId).map { it.toDomain() }

    override suspend fun saveIdea(idea: ActivityIdea) = dao.upsertIdea(
        ActivityIdeaEntity(idea.id, idea.listId, idea.title, idea.description, idea.motivation, clock.millis()),
    )

    override suspend fun deleteIdea(id: String) = dao.deleteIdea(id, clock.millis())
}

private fun ActivityListEntity.toDomain() = ActivityList(id, name, categoryId, scratchpad)

private fun ActivityIdeaEntity.toDomain() = ActivityIdea(id, listId, title, description, motivation)
