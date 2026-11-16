package eu.edzards.handyapp.feature.activities.domain

import eu.edzards.handyapp.feature.calendar.domain.Event
import eu.edzards.handyapp.feature.calendar.domain.EventKind
import java.time.Instant

const val MOTIVATION_STEP = 10

/** Picks an idea with probability proportional to its motivation (floored at 1); [roll] is in [0, 1). */
fun List<ActivityIdea>.suggest(excluded: Set<String>, roll: Double): ActivityIdea? {
    val pool = filter { it.id !in excluded }
    if (pool.isEmpty()) return null
    val weights = pool.map { it.motivation.coerceAtLeast(1) }
    var target = roll.coerceIn(0.0, 0.999999) * weights.sum()
    for ((i, idea) in pool.withIndex()) {
        target -= weights[i]
        if (target < 0) return idea
    }
    return pool.last()
}

fun ActivityIdea.accepted() = copy(motivation = (motivation + MOTIVATION_STEP).coerceAtMost(100))

fun ActivityIdea.rejected() = copy(motivation = (motivation - MOTIVATION_STEP).coerceAtLeast(0))

/** SLOT events of [categoryId] ending after [now] that no activity event overlaps yet. */
fun List<Event>.openSlots(categoryId: String, now: Instant): List<Event> {
    val filled = filter { it.kind == EventKind.EVENT && it.activityIdeaId != null }
    return filter { it.kind == EventKind.SLOT && it.categoryId == categoryId && it.end.isAfter(now) }
        .filter { slot -> filled.none { it.start < slot.end && it.end > slot.start } }
        .sortedBy { it.start }
}
