package eu.edzards.handyapp.core.notification.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.core.notification.domain.NotificationRule
import eu.edzards.handyapp.core.notification.domain.NotificationRuleRepository
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock

@Entity(tableName = "notification_rules", indices = [Index("target", "targetId")])
data class NotificationRuleEntity(
    @PrimaryKey val id: String,
    val target: NotificationTarget,
    val targetId: String?,
    val minutesBefore: Int,
    val minuteOfDay: Int?,
    val enabled: Boolean,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

@Dao
interface NotificationRuleDao {
    @Query("SELECT * FROM notification_rules WHERE deleted = 0 AND target = :target AND targetId IS :targetId")
    fun observeRules(target: NotificationTarget, targetId: String?): Flow<List<NotificationRuleEntity>>

    @Upsert
    suspend fun upsertRule(rule: NotificationRuleEntity)

    @Query("UPDATE notification_rules SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun deleteRule(id: String, now: Long)
}

class NotificationRuleRepositoryImpl(db: AppDatabase, private val clock: Clock) : NotificationRuleRepository {
    private val dao = db.notificationRuleDao()

    override fun observeRules(target: NotificationTarget, targetId: String?) =
        dao.observeRules(target, targetId).map { list ->
            list.map { NotificationRule(it.id, it.target, it.targetId, it.minutesBefore, it.minuteOfDay, it.enabled) }
        }

    override suspend fun saveRule(rule: NotificationRule) = with(rule) {
        dao.upsertRule(NotificationRuleEntity(id, target, targetId, minutesBefore, minuteOfDay, enabled, clock.millis()))
    }

    override suspend fun deleteRule(id: String) = dao.deleteRule(id, clock.millis())
}
