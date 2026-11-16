package eu.edzards.handyapp.core.notification.domain

import eu.edzards.handyapp.feature.calendar.domain.Event

/** Schedules the notifications of an event from its EVENT [NotificationRule]s; call after every save or retime. */
interface EventNotifier {
    suspend fun schedule(event: Event)
    suspend fun cancel(eventId: String)
}

