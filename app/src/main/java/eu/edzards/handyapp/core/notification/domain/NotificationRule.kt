package eu.edzards.handyapp.core.notification.domain

import eu.edzards.handyapp.core.newId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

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

/** Replaces the [target]'s rules with one per distinct offset in [minutesBefore], keeping rules that stay. */
suspend fun NotificationRuleRepository.setOffsets(target: NotificationTarget, targetId: String, minutesBefore: List<Int>) {
    val existing = observeRules(target, targetId).first()
    existing.filter { it.minutesBefore !in minutesBefore }.forEach { deleteRule(it.id) }
    val kept = existing.map { it.minutesBefore }.toSet()
    minutesBefore.distinct().filter { it !in kept }.forEach {
        saveRule(NotificationRule(target = target, targetId = targetId, minutesBefore = it))
    }
}

suspend fun NotificationRuleRepository.deleteRules(target: NotificationTarget, targetId: String) =
    observeRules(target, targetId).first().forEach { deleteRule(it.id) }
