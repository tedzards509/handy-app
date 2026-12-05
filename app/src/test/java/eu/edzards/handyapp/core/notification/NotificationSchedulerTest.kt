package eu.edzards.handyapp.core.notification

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.notification.data.NotificationRuleRepositoryImpl
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.feature.calendar.data.CalendarRepositoryImpl
import eu.edzards.handyapp.feature.calendar.data.ExternalCalendars
import eu.edzards.handyapp.feature.calendar.domain.Calendar
import eu.edzards.handyapp.feature.calendar.domain.Category
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.reminders.data.ReminderRepositoryImpl
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

@RunWith(AndroidJUnit4::class)
class NotificationSchedulerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val now = Instant.parse("2026-11-16T08:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val calendar = CalendarRepositoryImpl(db, clock, ExternalCalendars(context))
    private val rules = NotificationRuleRepositoryImpl(db, clock)
    private val reminders = ReminderRepositoryImpl(db, clock)
    private val scheduler = NotificationScheduler(context, rules, reminders, calendar, clock)

    @After
    fun close() = db.close()

    @Test
    fun eventsInHiddenCalendarsAndCategoriesAreArmed() = runBlocking {
        calendar.saveCalendar(Calendar("hidden", "Hidden", 0, visible = false))
        calendar.saveCalendar(Calendar("shown", "Shown", 0))
        calendar.saveCategory(Category("cat", "Sport", 0, visible = false))
        val inHiddenCalendar = event("a", "hidden", null, hours = 2)
        val inHiddenCategory = event("b", "shown", "cat", hours = 3)
        listOf(inHiddenCalendar, inHiddenCategory).forEach {
            calendar.saveEvent(it)
            rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = it.id, minutesBefore = 10))
        }

        assertTrue(calendar.observeEvents(now, now.plus(1, ChronoUnit.DAYS)).first().isEmpty())
        scheduler.rescheduleAll()

        val armed = armed(NotificationReceiver.ACTION_FIRE)
        val expected = listOf(inHiddenCalendar, inHiddenCategory).map { it.start.minus(10, ChronoUnit.MINUTES).toEpochMilli() }
        assertEquals(expected, armed)
    }

    @Test
    fun onlyNearEventsAreArmedAndARefreshFollowsTomorrow() = runBlocking {
        calendar.saveCalendar(Calendar("c", "C", 0))
        val near = event("near", "c", null, hours = 24)
        val far = event("far", "c", null, hours = 24 * 10)
        listOf(near, far).forEach {
            calendar.saveEvent(it)
            rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = it.id, minutesBefore = 0))
        }

        scheduler.rescheduleAll()
        scheduler.schedule(far)

        assertEquals(listOf(near.start.toEpochMilli()), armed(NotificationReceiver.ACTION_FIRE))
        assertEquals(listOf(now.plus(1, ChronoUnit.DAYS).toEpochMilli()), armed(NotificationReceiver.ACTION_REFRESH))
    }

    @Test
    fun farEventWithALargeOffsetIsArmedWhenItsFireTimeIsNear() = runBlocking {
        calendar.saveCalendar(Calendar("c", "C", 0))
        val trip = event("trip", "c", null, hours = 24 * 8)
        calendar.saveEvent(trip)
        rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = trip.id, minutesBefore = 10080))

        scheduler.rescheduleAll()

        assertEquals(listOf(trip.start.minus(7, ChronoUnit.DAYS).toEpochMilli()), armed(NotificationReceiver.ACTION_FIRE))
    }

    @Test
    fun firedEventPostsAndArmsItsNextOffset() = runBlocking {
        calendar.saveCalendar(Calendar("c", "C", 0))
        val meeting = event("m", "c", null, hours = 2)
        calendar.saveEvent(meeting)
        listOf(60, 10).forEach { rules.saveRule(NotificationRule(target = NotificationTarget.EVENT, targetId = meeting.id, minutesBefore = it)) }
        val firstFire = meeting.start.minus(60, ChronoUnit.MINUTES)
        val later = Clock.fixed(firstFire.plusSeconds(1), ZoneOffset.UTC)

        NotificationScheduler(context, rules, reminders, calendar, later).onFire(NotificationTarget.EVENT, meeting.id)

        assertEquals(listOf(meeting.start.minus(10, ChronoUnit.MINUTES).toEpochMilli()), armed(NotificationReceiver.ACTION_FIRE))
        assertEquals(1, shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.size)
    }

    @Test
    fun reminderWithoutRulesFiresAtItsDueTimeAndDisablingDisarms() = runBlocking {
        val reminder = Reminder(title = "Water plants", anchorAt = now.plus(2, ChronoUnit.HOURS))
        reminders.saveReminder(reminder)

        scheduler.schedule(reminder)
        assertEquals(listOf(reminder.nextDueAt.toEpochMilli()), armed(NotificationReceiver.ACTION_FIRE))

        scheduler.schedule(reminder.copy(enabled = false))
        assertEquals(emptyList<Long>(), armed(NotificationReceiver.ACTION_FIRE))
    }

    private fun armed(action: String) = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.action == action }
        .map { it.triggerAtTime }
        .sorted()

    private fun event(id: String, calendarId: String, categoryId: String?, hours: Long) = Event(
        id = id,
        calendarId = calendarId,
        title = id,
        start = now.plus(hours, ChronoUnit.HOURS),
        end = now.plus(hours + 1, ChronoUnit.HOURS),
        categoryId = categoryId,
    )
}
