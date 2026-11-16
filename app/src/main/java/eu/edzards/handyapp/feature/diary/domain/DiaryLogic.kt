package eu.edzards.handyapp.feature.diary.domain

import java.time.LocalDate

/** The viewed day moves along when it was the old today; browsing history stays put. */
fun followToday(viewed: LocalDate, oldToday: LocalDate, newToday: LocalDate): LocalDate =
    if (viewed == oldToday) newToday else viewed

/** Active fields plus archived ones that the entry has a value for, so old entries show what was recorded. */
fun fieldsForEntry(fields: List<DiaryField>, entry: DiaryEntry?): List<DiaryField> {
    val recorded = entry?.values?.map { it.fieldId }?.toSet().orEmpty()
    return fields.filter { !it.archived || it.id in recorded }.sortedBy { it.position }
}

/** Fields to save for an edit: in place when meaning is unchanged, otherwise archive and replace. */
fun applyFieldEdit(old: DiaryField, label: String, type: DiaryFieldType, options: List<DiaryOption>): List<DiaryField> {
    val keptAll = old.options.all { o -> options.any { it.id == o.id } }
    if (type == old.type && keptAll) return listOf(old.copy(label = label, options = options))
    return listOf(
        old.copy(archived = true),
        DiaryField(label = label, type = type, options = options, position = old.position, replacesFieldId = old.id),
    )
}

/** Returns only the fields whose position changed after moving the item at [from] to [to]. */
fun moveField(fields: List<DiaryField>, from: Int, to: Int): List<DiaryField> {
    if (from !in fields.indices || to !in fields.indices || from == to) return emptyList()
    val moved = fields.toMutableList().apply { add(to, removeAt(from)) }
    return moved.mapIndexedNotNull { i, f -> f.takeIf { it.position != i }?.copy(position = i) }
}

fun DiaryFieldType.hasOptions() = this == DiaryFieldType.CHOICE || this == DiaryFieldType.SINGLE_CHOICE

/** Selection after tapping [id]: single choice keeps one option (tapping it again clears), multiple choice toggles. */
fun toggleOption(type: DiaryFieldType, selected: List<String>, id: String): List<String> = when {
    id in selected -> selected - id
    type == DiaryFieldType.SINGLE_CHOICE -> listOf(id)
    else -> selected + id
}
