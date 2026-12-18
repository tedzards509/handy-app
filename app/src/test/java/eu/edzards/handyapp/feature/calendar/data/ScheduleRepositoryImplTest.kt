package eu.edzards.handyapp.feature.calendar.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.notification.data.NotificationRuleRepositoryImpl
import eu.edzards.handyapp.feature.calendar.domain.ApplyScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.ScheduleItem
import eu.edzards.handyapp.feature.calendar.domain.ScheduleTemplate
import eu.edzards.handyapp.feature.calendar.domain.WeekNote
import eu.edzards.handyapp.feature.calendar.ui.FakeNotifier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class ScheduleRepositoryImplTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val clock = Clock.fixed(Instant.parse("2026-11-16T08:00:00Z"), ZoneOffset.UTC)
    private val schedules = ScheduleRepositoryImpl(db, clock)
    private val calendar = CalendarRepositoryImpl(db, clock, ExternalCalendars(context))
    private val apply = ApplyScheduleTemplate(schedules, calendar, NotificationRuleRepositoryImpl(db, clock), FakeNotifier())

    @After
    fun close() = db.close()

    @Test
    fun weekNoteSurvivesApplyingAndClearingATemplate() = runBlocking {
        val week = LocalDate.parse("2026-11-16")
        val template = ScheduleTemplate(name = "Term")
        schedules.saveTemplate(template)
        schedules.saveItem(ScheduleItem(templateId = template.id, dayOfWeek = DayOfWeek.MONDAY, start = LocalTime.of(9, 0), end = LocalTime.of(10, 0), title = "Lecture"))
        schedules.saveWeekNote(WeekNote(week, "Exam on Friday"))

        apply.assign(template.id, listOf(week), "c", ZoneOffset.UTC)
        apply.clear(listOf(week), ZoneOffset.UTC)

        assertEquals(listOf(WeekNote(week, "Exam on Friday")), schedules.observeWeekNotes(week, week).first())
        assertEquals(emptyList<Any>(), schedules.observeAssignments(week, week).first())
    }
}
