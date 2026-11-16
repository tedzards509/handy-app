package eu.edzards.handyapp.feature.activities.domain

import eu.edzards.handyapp.core.newId

/** [categoryId] links to a calendar Category whose time slots this list fills. */
data class ActivityList(
    val id: String = newId(),
    val name: String,
    val categoryId: String? = null,
    val scratchpad: String = "",
)

/** [motivation] ranges 0..100 and moves with accepted/rejected suggestions. */
data class ActivityIdea(
    val id: String = newId(),
    val listId: String,
    val title: String,
    val description: String = "",
    val motivation: Int = DEFAULT_MOTIVATION,
) {
    companion object {
        const val DEFAULT_MOTIVATION = 50
    }
}
