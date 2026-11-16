package eu.edzards.handyapp.feature.diary.domain

import eu.edzards.handyapp.core.newId
import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class DiaryFieldType { SCALE, MOOD, YES_NO, CHOICE, TEXT, SINGLE_CHOICE }

/**
 * Old entries keep pointing at the field ids they were recorded with, so a field's meaning must never change:
 * relabeling or reordering is an edit, changing [type] or removing [options] means archiving this field
 * and creating a new one with [replacesFieldId] set.
 */
data class DiaryField(
    val id: String = newId(),
    val label: String,
    val type: DiaryFieldType,
    val options: List<DiaryOption> = emptyList(),
    val position: Int = 0,
    val archived: Boolean = false,
    val replacesFieldId: String? = null,
)

@Serializable
data class DiaryOption(val id: String = newId(), val label: String)

data class DiaryEntry(val date: LocalDate, val values: List<DiaryValue>)

/** SCALE (1-10), MOOD (1-5) and YES_NO (0/1) use [number]; TEXT uses [text]; CHOICE (multiple) and SINGLE_CHOICE (exactly one) use [optionIds]. New types are appended: enums are stored by name. */
data class DiaryValue(
    val fieldId: String,
    val number: Int? = null,
    val text: String? = null,
    val optionIds: List<String> = emptyList(),
)
