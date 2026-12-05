package eu.edzards.handyapp.core.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import eu.edzards.handyapp.MainActivity
import eu.edzards.handyapp.R
import eu.edzards.handyapp.core.notification.domain.DiaryNotifier
import eu.edzards.handyapp.core.notification.domain.EventNotifier
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import eu.edzards.handyapp.core.notification.domain.ReminderNotifier
import eu.edzards.handyapp.core.notification.domain.nextDailyFire
import eu.edzards.handyapp.core.notification.domain.nextFireTime
import eu.edzards.handyapp.feature.calendar.domain.CalendarRepository
import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.reminders.domain.Reminder
import eu.edzards.handyapp.feature.reminders.domain.ReminderRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * One exact alarm per target (the earliest upcoming offset); [NotificationReceiver] posts it and re-arms the next.
 * Events and reminders use their [NotificationRule]s; reminders without rules notify at the due time.
 */
class NotificationScheduler(
    context: Context,
    private val rules: NotificationRuleRepository,
    private val reminders: ReminderRepository,
    private val calendar: CalendarRepository,
    private val clock: Clock,
) : EventNotifier, ReminderNotifier, DiaryNotifier {
    private val app = context.applicationContext
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)

    init {
        listOf(CHANNEL_EVENTS to R.string.channel_events, CHANNEL_REMINDERS to R.string.channel_reminders, CHANNEL_DIARY to R.string.channel_diary)
            .forEach { (id, name) ->
                notifications.createNotificationChannel(NotificationChannel(id, app.getString(name), NotificationManager.IMPORTANCE_DEFAULT))
            }
    }

    /** Arms only within [EVENT_HORIZON_DAYS]; the daily refresh arms later events as they come closer. */
    override suspend fun schedule(event: Event) {
        val fire = nextFireTime(event.start, enabledOffsets(NotificationTarget.EVENT, event.id), now())
        arm(NotificationTarget.EVENT, event.id, fire?.takeIf { it < horizon() })
    }

    override suspend fun cancel(eventId: String) = disarm(NotificationTarget.EVENT, eventId)

    override suspend fun schedule(reminder: Reminder) {
        val offsets = enabledOffsets(NotificationTarget.REMINDER, reminder.id)
        val fire = if (reminder.enabled) nextFireTime(reminder.nextDueAt, offsets.ifEmpty { listOf(0) }, now()) else null
        arm(NotificationTarget.REMINDER, reminder.id, fire)
    }

    override fun cancelReminder(id: String) = disarm(NotificationTarget.REMINDER, id)

    override suspend fun scheduleDiary() {
        val rule = rules.observeRules(NotificationTarget.DIARY, null).first().firstOrNull { it.enabled }
        arm(NotificationTarget.DIARY, DIARY_ID, rule?.minuteOfDay?.let { nextDailyFire(it, now(), clock.zone) })
    }

    /**
     * Boot, app update, app start, clock or time zone change, and daily via a refresh alarm. Events are armed only
     * a few days ahead: the system caps an app at about 500 alarms. The refresh is armed first so a failure below
     * cannot break the daily chain.
     */
    suspend fun rescheduleAll() {
        val refresh = PendingIntent.getBroadcast(
            app, 0, Intent(app, NotificationReceiver::class.java).setAction(NotificationReceiver.ACTION_REFRESH), PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.setAndAllowWhileIdle(AlarmManager.RTC, now().plus(1, ChronoUnit.DAYS).toEpochMilli(), refresh)
        scheduleDiary()
        reminders.observeReminders().first().forEach { schedule(it) }
        // Events far out can still fire within the horizon through a large offset; schedule() drops later fire times.
        calendar.notifiableEvents(now(), now().plus(EVENT_QUERY_DAYS, ChronoUnit.DAYS)).forEach { schedule(it) }
    }

    /** Called by the receiver when an alarm fires: posts the notification, then re-arms the next offset. */
    suspend fun onFire(target: NotificationTarget, id: String) {
        when (target) {
            NotificationTarget.EVENT -> calendar.getEvent(id)?.let {
                post(CHANNEL_EVENTS, id, it.title, it.description, null)
                schedule(it)
            }
            NotificationTarget.REMINDER -> reminders.getReminder(id)?.let {
                post(CHANNEL_REMINDERS, id, it.title, it.notes, completeAction(id))
                schedule(it)
            }
            NotificationTarget.DIARY -> {
                post(CHANNEL_DIARY, id, app.getString(R.string.nav_diary), "", null)
                scheduleDiary()
            }
        }
    }

    override suspend fun complete(reminderId: String) {
        reminders.complete(reminderId)
        notifications.cancel(reminderId.hashCode())
        reminders.getReminder(reminderId)?.let { schedule(it) }
    }

    private fun now(): Instant = clock.instant()

    private fun horizon(): Instant = now().plus(EVENT_HORIZON_DAYS, ChronoUnit.DAYS)

    private suspend fun enabledOffsets(target: NotificationTarget, id: String) =
        rules.observeRules(target, id).first().filter { it.enabled }.map { it.minutesBefore }

    private fun arm(target: NotificationTarget, id: String, at: Instant?) {
        if (at == null) return disarm(target, id)
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), alarmIntent(target, id))
        } catch (e: IllegalStateException) { // alarm limit reached; the next refresh retries
            Log.w(TAG, "Cannot arm $target $id", e)
        }
    }

    private fun disarm(target: NotificationTarget, id: String) = alarms.cancel(alarmIntent(target, id))

    private fun alarmIntent(target: NotificationTarget, id: String): PendingIntent {
        val intent = Intent(app, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_FIRE)
            .setData(Uri.parse("handyapp://alarm/${target.name}/$id"))
            .putExtra(NotificationReceiver.EXTRA_TARGET, target.name)
            .putExtra(NotificationReceiver.EXTRA_ID, id)
        return PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun completeAction(reminderId: String): NotificationCompat.Action {
        val intent = Intent(app, NotificationReceiver::class.java)
            .setAction(NotificationReceiver.ACTION_COMPLETE)
            .setData(Uri.parse("handyapp://complete/$reminderId"))
            .putExtra(NotificationReceiver.EXTRA_ID, reminderId)
        val pending = PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Action(0, app.getString(R.string.reminder_done), pending)
    }

    private fun post(channel: String, id: String, title: String, text: String, action: NotificationCompat.Action?) {
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(app, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .apply { if (text.isNotBlank()) setContentText(text) }
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply { if (action != null) addAction(action) }
            .build()
        // Silently dropped by the system when POST_NOTIFICATIONS is denied.
        notifications.notify(id.hashCode(), notification)
    }

    companion object {
        const val CHANNEL_EVENTS = "events"
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_DIARY = "diary"
        private const val EVENT_HORIZON_DAYS = 3L
        private const val EVENT_QUERY_DAYS = 366L
        private const val TAG = "NotificationScheduler"
        private const val DIARY_ID = "diary"
    }
}
