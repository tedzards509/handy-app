package eu.edzards.handyapp.feature.notes.domain

import eu.edzards.handyapp.core.newId
import java.time.Instant

data class Folder(
    val id: String = newId(),
    val parentId: String? = null,
    val name: String,
)

/** All structure (title, lists, checklist state) lives in the markdown [body]. */
data class Note(
    val id: String = newId(),
    val folderId: String? = null,
    val body: String = "",
    val createdAt: Instant,
    val updatedAt: Instant = createdAt,
)

/** A browser card: [title] and [preview] are derived from the body; [title] is blank for a blank note. */
data class NoteSummary(
    val id: String,
    val folderId: String?,
    val title: String,
    val preview: String,
)
