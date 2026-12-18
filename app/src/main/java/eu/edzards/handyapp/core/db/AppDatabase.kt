package eu.edzards.handyapp.core.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import eu.edzards.handyapp.core.notification.data.NotificationRuleDao
import eu.edzards.handyapp.core.notification.data.NotificationRuleEntity
import eu.edzards.handyapp.feature.activities.data.ActivityDao
import eu.edzards.handyapp.feature.activities.data.ActivityIdeaEntity
import eu.edzards.handyapp.feature.activities.data.ActivityListEntity
import eu.edzards.handyapp.feature.calendar.data.CalendarDao
import eu.edzards.handyapp.feature.calendar.data.CalendarEntity
import eu.edzards.handyapp.feature.calendar.data.CategoryEntity
import eu.edzards.handyapp.feature.calendar.data.EventEntity
import eu.edzards.handyapp.feature.calendar.data.ScheduleDao
import eu.edzards.handyapp.feature.calendar.data.ScheduleItemEntity
import eu.edzards.handyapp.feature.calendar.data.ScheduleTemplateEntity
import eu.edzards.handyapp.feature.calendar.data.WeekAssignmentEntity
import eu.edzards.handyapp.feature.calendar.data.WeekNoteEntity
import eu.edzards.handyapp.feature.diary.data.DiaryDao
import eu.edzards.handyapp.feature.diary.data.DiaryEntryEntity
import eu.edzards.handyapp.feature.diary.data.DiaryFieldEntity
import eu.edzards.handyapp.feature.diary.data.DiaryValueEntity
import eu.edzards.handyapp.feature.notes.data.FolderEntity
import eu.edzards.handyapp.feature.notes.data.NoteDao
import eu.edzards.handyapp.feature.notes.data.NoteEntity
import eu.edzards.handyapp.feature.notes.data.NoteWidgetEntity
import eu.edzards.handyapp.feature.reminders.data.ReminderCompletionEntity
import eu.edzards.handyapp.feature.reminders.data.ReminderDao
import eu.edzards.handyapp.feature.reminders.data.ReminderEntity

@Database(
    version = 1,
    entities = [
        FolderEntity::class,
        NoteEntity::class,
        NoteWidgetEntity::class,
        DiaryFieldEntity::class,
        DiaryEntryEntity::class,
        DiaryValueEntity::class,
        ActivityListEntity::class,
        ActivityIdeaEntity::class,
        CalendarEntity::class,
        CategoryEntity::class,
        EventEntity::class,
        ScheduleTemplateEntity::class,
        ScheduleItemEntity::class,
        WeekAssignmentEntity::class,
        WeekNoteEntity::class,
        ReminderEntity::class,
        ReminderCompletionEntity::class,
        NotificationRuleEntity::class,
    ],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao
    abstract fun diaryDao(): DiaryDao
    abstract fun activityDao(): ActivityDao
    abstract fun calendarDao(): CalendarDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun reminderDao(): ReminderDao
    abstract fun notificationRuleDao(): NotificationRuleDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "handyapp.db").build()
    }
}
