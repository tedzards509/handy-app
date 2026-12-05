package eu.edzards.handyapp.feature.diary.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.edzards.handyapp.core.notification.NotificationScheduler
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val DIARY_RULE_ID = "diary-daily"

class DiaryNotificationViewModel(
    private val rules: NotificationRuleRepository,
    private val scheduler: NotificationScheduler,
) : ViewModel() {
    val rule = rules.observeRules(NotificationTarget.DIARY, null)
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(enabled: Boolean, minuteOfDay: Int) {
        viewModelScope.launch {
            rules.saveRule(NotificationRule(DIARY_RULE_ID, NotificationTarget.DIARY, minuteOfDay = minuteOfDay, enabled = enabled))
            scheduler.scheduleDiary()
        }
    }
}
