package eu.edzards.handyapp.core.notification.domain

import eu.edzards.handyapp.core.newId
import kotlinx.coroutines.flow.Flow

enum class NotificationTarget { EVENT, REMINDER, DIARY }

/**
 * EVENT/REMINDER rules fire [minutesBefore] the target's start/due time.
 * The DIARY rule has no [targetId] and fires daily at [minuteOfDay].
 */
data class NotificationRule(
    val id: String = newId(),
    val target: NotificationTarget,
    val targetId: String? = null,
    val minutesBefore: Int = 0,
    val minuteOfDay: Int? = null,
    val enabled: Boolean = true,
)

interface NotificationRuleRepository {
    fun observeRules(target: NotificationTarget, targetId: String?): Flow<List<NotificationRule>>
    suspend fun saveRule(rule: NotificationRule)
    suspend fun deleteRule(id: String)
}
