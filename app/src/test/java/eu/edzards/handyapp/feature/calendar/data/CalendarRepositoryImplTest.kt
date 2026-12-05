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
import eu.edzards.handyapp.feature.calendar.domain.Event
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
    fun searchMatchesWildcardCharactersLiterally() = runBlocking {
        repository.saveCalendar(Calendar("c", "C", 0))
        listOf("50% off", "500 off", "a_b", "axb").forEach {
            repository.saveEvent(Event(calendarId = "c", title = it, start = now, end = now.plusSeconds(3600)))
        }

        assertEquals(listOf("50% off"), repository.searchEvents("0%").first().map { it.title })
        assertEquals(listOf("a_b"), repository.searchEvents("a_").first().map { it.title })
    }

    @Test
    fun refreshKeepsCalendarsOfASourceWithoutPermission() = runBlocking {
        repository.saveCalendar(Calendar("system-1", "Work", 0, CalendarSource.SYSTEM, "1"))
        shadowOf(context as Application).grantPermissions(Manifest.permission.READ_CONTACTS)

        repository.refreshExternalCalendars()

        assertEquals(listOf(BIRTHDAYS_CALENDAR_ID, "system-1"), repository.observeCalendars().first().map { it.id }.sorted())
    }
}
