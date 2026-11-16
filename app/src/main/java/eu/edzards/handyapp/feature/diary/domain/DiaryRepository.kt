package eu.edzards.handyapp.feature.diary.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface DiaryRepository {
    fun observeFields(includeArchived: Boolean = false): Flow<List<DiaryField>>
    suspend fun saveField(field: DiaryField)
    suspend fun archiveField(id: String)

    fun observeEntry(date: LocalDate): Flow<DiaryEntry?>
    fun observeEntryDates(): Flow<List<LocalDate>>
    suspend fun ensureEntry(date: LocalDate)
    suspend fun saveValue(date: LocalDate, value: DiaryValue)
}
