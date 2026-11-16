package eu.edzards.handyapp.feature.activities.domain

const val MOTIVATION_STEP = 1
const val MIN_MOTIVATION = 1
const val MAX_MOTIVATION = 10

/** Picks an idea with probability proportional to its motivation; [roll] is in [0, 1). */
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

fun ActivityIdea.accepted() = copy(motivation = (motivation + MOTIVATION_STEP).coerceAtMost(MAX_MOTIVATION))

fun ActivityIdea.rejected() = copy(motivation = (motivation - MOTIVATION_STEP).coerceAtLeast(MIN_MOTIVATION))
