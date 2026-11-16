package eu.edzards.handyapp.feature.notes.domain

import eu.edzards.handyapp.core.newId
import kotlinx.serialization.Serializable
import java.time.Instant

data class Folder(
    val id: String = newId(),
    val parentId: String? = null,
    val name: String,
)

data class Note(
    val id: String = newId(),
    val folderId: String? = null,
    val title: String = "",
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = createdAt,
)

data class NoteWidget(
    val id: String = newId(),
    val noteId: String,
    val position: Int,
    val content: WidgetContent,
)

/** Adding a widget type: add a subclass here and a branch in WidgetCodec. */
sealed interface WidgetContent {
    @Serializable
    data class Text(val text: String = "") : WidgetContent

    @Serializable
    data class Checklist(val items: List<ChecklistItem> = emptyList()) : WidgetContent

    /** A widget this app version cannot read (newer type or corrupt payload); preserved verbatim. */
    data class Unknown(val type: String, val payload: String) : WidgetContent
}

@Serializable
data class ChecklistItem(
    val id: String = newId(),
    val text: String = "",
    val checked: Boolean = false,
)
