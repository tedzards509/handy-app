package eu.edzards.handyapp.feature.activities.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class ActivityRepositoryImplTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    private val repo = ActivityRepositoryImpl(db, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC))

    @After
    fun close() = db.close()

    @Test
    fun deletingListDeletesItsIdeas() = runBlocking {
        val list = ActivityList(name = "Sport", categoryId = "c")
        repo.saveList(list)
        repo.saveIdea(ActivityIdea(listId = list.id, title = "Run"))
        repo.deleteList(list.id)
        assertTrue(repo.observeIdeas(list.id).first().isEmpty())
        assertTrue(repo.ideasForCategory("c").isEmpty())
    }
}
