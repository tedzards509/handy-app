package eu.edzards.handyapp.core.di

import android.content.Context
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.notification.NotificationScheduler
import eu.edzards.handyapp.core.notification.data.NotificationRuleRepositoryImpl
import eu.edzards.handyapp.core.notification.domain.DiaryNotifier
import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.ReminderNotifier
import eu.edzards.handyapp.feature.activities.data.ActivityRepositoryImpl
import eu.edzards.handyapp.feature.activities.domain.ActivityRepository
import eu.edzards.handyapp.feature.calendar.data.CalendarRepositoryImpl
import eu.edzards.handyapp.feature.calendar.data.ExternalCalendars
import eu.edzards.handyapp.feature.calendar.data.ScheduleRepositoryImpl
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.ScheduleRepository
import eu.edzards.handyapp.feature.diary.data.DiaryRepositoryImpl
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.notes.data.NoteRepositoryImpl
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.reminders.data.ReminderRepositoryImpl
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import eu.edzards.handyapp.core.time.DeviceClock
import java.time.Clock

class AppContainer(private val context: Context) {
    val clock: Clock = DeviceClock
    val database: AppDatabase by lazy { AppDatabase.create(context) }

    val noteRepository: NoteRepository by lazy { NoteRepositoryImpl(database, clock) }
    val diaryRepository: DiaryRepository by lazy { DiaryRepositoryImpl(database, clock) }
    val activityRepository: ActivityRepository by lazy { ActivityRepositoryImpl(database, clock) }
    val calendarRepository: CalendarRepository by lazy { CalendarRepositoryImpl(database, clock, ExternalCalendars(context)) }
    val scheduleRepository: ScheduleRepository by lazy { ScheduleRepositoryImpl(database, clock) }
    val reminderRepository: ReminderRepository by lazy { ReminderRepositoryImpl(database, clock) }
    val notificationRuleRepository: NotificationRuleRepository by lazy { NotificationRuleRepositoryImpl(database, clock) }
    val notificationScheduler: NotificationScheduler by lazy {
        NotificationScheduler(context, notificationRuleRepository, reminderRepository, calendarRepository, clock)
    }
    val eventNotifier: EventNotifier get() = notificationScheduler
    val reminderNotifier: ReminderNotifier get() = notificationScheduler
    val diaryNotifier: DiaryNotifier get() = notificationScheduler
}
