package eu.edzards.handyapp.feature.diary.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_fields WHERE deleted = 0 AND (archived = 0 OR :includeArchived) ORDER BY position")
    fun observeFields(includeArchived: Boolean): Flow<List<DiaryFieldEntity>>

    @Upsert
    suspend fun upsertFields(fields: List<DiaryFieldEntity>)

    @Query("UPDATE diary_fields SET archived = 1, updatedAt = :now WHERE id = :id")
    suspend fun archiveField(id: String, now: Long)

    @Transaction
    @Query("SELECT * FROM diary_entries WHERE deleted = 0 AND date = :date")
    fun observeEntry(date: LocalDate): Flow<DiaryEntryWithValues?>

    @Query("SELECT date FROM diary_entries WHERE deleted = 0 ORDER BY date DESC")
    fun observeEntryDates(): Flow<List<LocalDate>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntryIfAbsent(entry: DiaryEntryEntity)

    @Upsert
    suspend fun upsertValue(value: DiaryValueEntity)
}
