package eu.edzards.handyapp.feature.calendar.data

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.CalendarSource
import eu.edzards.handyapp.feature.calendar.domain.DEADLINES_CALENDAR_ID
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import eu.edzards.handyapp.feature.calendar.domain.OWN_CALENDAR_ID
import eu.edzards.handyapp.feature.calendar.domain.deadlinesCalendarId
import eu.edzards.handyapp.feature.calendar.domain.defaultLocal
import eu.edzards.handyapp.feature.calendar.domain.defaultLocalCalendarId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val now = Instant.parse("2026-11-16T08:00:00Z")
    private val repository = CalendarRepositoryImpl(db, Clock.fixed(now, ZoneOffset.UTC), ExternalCalendars(context))

    @After
    fun close() = db.close()

    @Test
    fun refreshKeepsCalendarsOfASourceWithoutPermission() = runBlocking {
        repository.saveCalendar(Calendar("system-1", "Work", 0, CalendarSource.SYSTEM, "1"))
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CONTACTS)

        repository.refreshExternalCalendars()

        assertEquals(listOf(BIRTHDAYS_CALENDAR_ID, "system-1"), repository.observeCalendars().first().map { it.id }.sorted())
    }

    @Test
    fun hiddenDeadlinesCalendarHidesItsEventsButNotTheDeadlines() = runBlocking {
        val calendarId = repository.deadlinesCalendarId("Deadlines", 0)
        repository.saveCalendar(Calendar(OWN_CALENDAR_ID, "Personal", 0))
        val deadline = Event(
            id = "deadline-a", calendarId = calendarId, title = "Taxes", start = now, end = now.plusSeconds(3600),
            kind = EventKind.DEADLINE, activityIdeaId = "a",
        )
        repository.saveEvent(deadline)
        repository.saveEvent(Event(id = "e", calendarId = OWN_CALENDAR_ID, title = "Run", start = now, end = now.plusSeconds(3600)))
        val range = now.minusSeconds(60) to now.plusSeconds(7200)
        assertEquals(setOf("deadline-a", "e"), repository.observeEvents(range.first, range.second).first().map { it.id }.toSet())

        val calendar = repository.observeCalendars().first().first { it.id == calendarId }
        repository.saveCalendar(calendar.copy(visible = false))

        assertEquals(listOf("e"), repository.observeEvents(range.first, range.second).first().map { it.id })
        assertEquals(listOf("deadline-a"), repository.observeDeadlines().first().map { it.id })
        assertEquals(2, repository.notifiableEvents(range.first, range.second).size)
        assertEquals(OWN_CALENDAR_ID, repository.observeCalendars().first().defaultLocal()?.id)
    }

    @Test
    fun deadlinesCalendarIsNeverTheDefaultOwnCalendar() = runBlocking {
        repository.deadlinesCalendarId("Deadlines", 0)
        assertEquals(null, repository.observeCalendars().first().defaultLocal())
        assertEquals(OWN_CALENDAR_ID, repository.defaultLocalCalendarId("Personal", 0))
        assertEquals(DEADLINES_CALENDAR_ID, repository.deadlinesCalendarId("Other", 1))
        assertEquals("Deadlines", repository.observeCalendars().first().first { it.id == DEADLINES_CALENDAR_ID }.name)
    }
}
