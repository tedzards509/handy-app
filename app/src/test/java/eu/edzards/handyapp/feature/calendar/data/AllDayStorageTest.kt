package eu.edzards.handyapp.feature.calendar.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.defaultLocalCalendarId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class AllDayStorageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val date = LocalDate.of(2026, 12, 24)

    @After
    fun close() = db.close()

    private fun repository(zone: String) =
        CalendarRepositoryImpl(db, Clock.fixed(Instant.EPOCH, ZoneId.of(zone)), ExternalCalendars(context))

    private fun midnight(day: LocalDate, zone: String) = day.atStartOfDay(ZoneId.of(zone)).toInstant()

    @Test
    fun allDayEventKeepsItsDateInAnotherZone() = runBlocking {
        val home = repository("Pacific/Auckland")
        val calendarId = home.defaultLocalCalendarId("Own", 0)
        assertEquals("local", calendarId)
        home.saveEvent(
            Event(
                id = "e", calendarId = calendarId, title = "t", allDay = true,
                start = midnight(date, "Pacific/Auckland"), end = midnight(date.plusDays(1), "Pacific/Auckland"),
            ),
        )

        val away = "America/Los_Angeles"
        val shown = repository(away).observeEvents(midnight(date, away), midnight(date.plusDays(1), away)).first()
        assertEquals(listOf(midnight(date, away)), shown.map { it.start })
        val nextDay = repository(away).observeEvents(midnight(date.plusDays(1), away), midnight(date.plusDays(2), away))
        assertEquals(emptyList<Event>(), nextDay.first())
    }
}
