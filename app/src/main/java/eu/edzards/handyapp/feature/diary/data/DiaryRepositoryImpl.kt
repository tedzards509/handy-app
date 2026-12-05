package eu.edzards.handyapp.feature.diary.data

import androidx.room.withTransaction
import eu.edzards.handyapp.core.db.AppDatabase
import eu.edzards.handyapp.feature.diary.domain.DiaryEntry
import eu.edzards.handyapp.feature.diary.domain.DiaryField
import eu.edzards.handyapp.feature.diary.domain.DiaryRepository
import eu.edzards.handyapp.feature.diary.domain.DiaryValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.LocalDate

class DiaryRepositoryImpl(private val db: AppDatabase, private val clock: Clock) : DiaryRepository {
    private val dao = db.diaryDao()

    override fun observeFields(includeArchived: Boolean) =
        dao.observeFields(includeArchived).map { list -> list.map { it.toDomain() } }

    override suspend fun saveFields(fields: List<DiaryField>) {
        val now = clock.millis()
        dao.upsertFields(
            fields.map { field ->
                DiaryFieldEntity(
                    id = field.id,
                    label = field.label,
                    type = field.type,
                    optionsJson = Json.encodeToString(field.options),
                    position = field.position,
                    archived = field.archived,
                    replacesFieldId = field.replacesFieldId,
                    updatedAt = now,
                )
            },
        )
    }

    override suspend fun archiveField(id: String) = dao.archiveField(id, clock.millis())

    override fun observeEntry(date: LocalDate): Flow<DiaryEntry?> = dao.observeEntry(date).map { row ->
        row?.let { DiaryEntry(it.entry.date, it.values.filterNot { v -> v.deleted }.map { v -> v.toDomain() }) }
    }

    override fun observeEntryDates() = dao.observeEntryDates()

    override suspend fun ensureEntry(date: LocalDate) =
        dao.insertEntryIfAbsent(DiaryEntryEntity(date.toString(), date, clock.millis()))

    override suspend fun saveValue(date: LocalDate, value: DiaryValue) {
        val entryId = date.toString()
        db.withTransaction {
            ensureEntry(date)
            dao.upsertValue(
                DiaryValueEntity(
                    id = "$entryId/${value.fieldId}",
                    entryId = entryId,
                    fieldId = value.fieldId,
                    number = value.number,
                    text = value.text,
                    optionIdsJson = value.optionIds.takeIf { it.isNotEmpty() }?.let { Json.encodeToString(it) },
                    updatedAt = clock.millis(),
                ),
            )
        }
    }
}

private fun DiaryFieldEntity.toDomain() = DiaryField(
    id = id,
    label = label,
    type = type,
    options = Json.decodeFromString(optionsJson),
    position = position,
    archived = archived,
    replacesFieldId = replacesFieldId,
)

private fun DiaryValueEntity.toDomain() = DiaryValue(
    fieldId = fieldId,
    number = number,
    text = text,
    optionIds = optionIdsJson?.let { Json.decodeFromString<List<String>>(it) }.orEmpty(),
)
