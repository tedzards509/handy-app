package eu.edzards.handyapp.feature.diary.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import eu.edzards.handyapp.feature.diary.domain.DiaryFieldType
import java.time.LocalDate

@Entity(tableName = "diary_fields", indices = [Index("replacesFieldId")])
data class DiaryFieldEntity(
    @PrimaryKey val id: String,
    val label: String,
    val type: DiaryFieldType,
    val optionsJson: String,
    val position: Int,
    val archived: Boolean,
    val replacesFieldId: String?,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** id is the ISO date, so entries created offline on two devices merge. */
@Entity(tableName = "diary_entries")
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val date: LocalDate,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

/** id is "entryId/fieldId": one value per field and day. */
@Entity(tableName = "diary_values", indices = [Index("entryId"), Index("fieldId")])
data class DiaryValueEntity(
    @PrimaryKey val id: String,
    val entryId: String,
    val fieldId: String,
    val number: Int?,
    val text: String?,
    val optionIdsJson: String?,
    val updatedAt: Long,
    val deleted: Boolean = false,
)

data class DiaryEntryWithValues(
    @Embedded val entry: DiaryEntryEntity,
    @Relation(parentColumn = "id", entityColumn = "entryId") val values: List<DiaryValueEntity>,
)
