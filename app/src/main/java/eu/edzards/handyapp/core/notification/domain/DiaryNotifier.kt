package eu.edzards.handyapp.core.notification.domain

/** Arms the daily diary prompt from the enabled DIARY [NotificationRule]; call after saving it. */
interface DiaryNotifier {
    suspend fun scheduleDiary()
}
