package eu.edzards.handyapp.feature.activities

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.feature.activities.data.ActivityRepositoryImpl
import eu.edzards.handyapp.feature.activities.domain.ActivityDeadlines
import eu.edzards.handyapp.feature.activities.domain.ActivityIdea
import eu.edzards.handyapp.feature.activities.domain.ActivityList
import eu.edzards.handyapp.feature.activities.domain.deadlineEventId
import eu.edzards.handyapp.feature.calendar.data.CalendarRepositoryImpl
import eu.edzards.handyapp.feature.calendar.data.ExternalCalendars
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.DEADLINES_CALENDAR_ID
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.ui.FakeNotifier
import eu.edzards.handyapp.feature.calendar.ui.FakeRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ActivityDeadlinesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val clock = Clock.fixed(Instant.parse("2026-11-16T08:00:00Z"), ZoneId.of("Europe/Berlin"))
    private val activities = ActivityRepositoryImpl(db, clock)
    private val calendar = CalendarRepositoryImpl(db, clock, ExternalCalendars(context))
    private val rules = FakeRules()
    private val notifier = FakeNotifier()
    private val deadlines = ActivityDeadlines(activities, calendar, rules, notifier, clock)

    private val list = ActivityList(name = "Admin", categoryId = "work")
    private val idea = ActivityIdea(listId = list.id, title = "Taxes", ideas = "Receipts")
    private val day = LocalDate.parse("2026-12-24")
    private val eventId = deadlineEventId(idea.id)

    @After
    fun close() = db.close()

    private suspend fun setUp() {
        deadlines.saveList(list)
        deadlines.saveIdea(idea, day, listOf(60), "Deadlines", 0)
    }

    @Test
    fun savingWithADeadlineCreatesTheLinkedEvent() = runBlocking {
        setUp()
        val event = checkNotNull(calendar.getEvent(eventId))
        assertEquals(DEADLINES_CALENDAR_ID, event.calendarId)
        assertEquals(EventKind.DEADLINE, event.kind)
        assertEquals(idea.id, event.activityIdeaId)
        assertEquals("work", event.categoryId)
        assertEquals("Taxes", event.title)
        assertEquals("Receipts", event.description)
        assertTrue(event.allDay)
        assertEquals(day.atStartOfDay(clock.zone).toInstant(), event.start)
        assertEquals(mapOf(idea.id to day), deadlines.observe().first())
        assertEquals(listOf(60), deadlines.reminders(idea.id))
        assertEquals(listOf(eventId), notifier.scheduled)
        assertEquals(CalendarSource.DEADLINES, calendar.observeCalendars().first().single().source)
    }

    @Test
    fun renamingAndMovingUpdatesTheEvent() = runBlocking {
        setUp()
        deadlines.saveIdea(idea.copy(title = "File taxes"), day.plusDays(1), listOf(0, 1440), "Deadlines", 0)
        val event = checkNotNull(calendar.getEvent(eventId))
        assertEquals("File taxes", event.title)
        assertEquals(mapOf(idea.id to day.plusDays(1)), deadlines.observe().first())
        assertEquals(listOf(0, 1440), deadlines.reminders(idea.id))
    }

    @Test
    fun clearingTheDeadlineDeletesTheEventAndItsNotifications() = runBlocking {
        setUp()
        deadlines.saveIdea(idea, null, listOf(60), "Deadlines", 0)
        assertNull(calendar.getEvent(eventId))
        assertTrue(rules.observeRules(NotificationTarget.EVENT, eventId).first().isEmpty())
        assertEquals(listOf(eventId), notifier.cancelled)
        assertEquals("Taxes", activities.observeIdeas(list.id).first().single().title)
    }

    @Test
    fun changingTheListCategoryMovesItsDeadlines() = runBlocking {
        setUp()
        deadlines.saveList(list.copy(categoryId = null))
        assertNull(checkNotNull(calendar.getEvent(eventId)).categoryId)
    }

    @Test
    fun deletingTheActivityOrListDeletesTheDeadline() = runBlocking {
        setUp()
        deadlines.deleteIdea(idea.id)
        assertNull(calendar.getEvent(eventId))

        deadlines.saveIdea(idea, day, emptyList(), "Deadlines", 0)
        deadlines.deleteList(list.id)
        assertNull(calendar.getEvent(eventId))
        assertTrue(deadlines.observe().first().isEmpty())
    }

    @Test
    fun calendarEditsShowInTheActivity() = runBlocking {
        setUp()
        val event = checkNotNull(calendar.getEvent(eventId))
        val moved = day.plusDays(3).atStartOfDay(clock.zone).toInstant()
        calendar.saveEvent(event.copy(start = moved, end = moved.plusSeconds(86_400)))
        assertEquals(mapOf(idea.id to day.plusDays(3)), deadlines.observe().first())

        calendar.deleteEvent(eventId)
        assertTrue(deadlines.observe().first().isEmpty())
    }
}
