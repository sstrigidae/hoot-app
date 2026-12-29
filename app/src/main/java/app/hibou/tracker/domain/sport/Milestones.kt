package app.hibou.tracker.domain.sport

import java.time.ZoneId

val MILESTONES = listOf(10, 50, 100)

/** The first milestone not yet reached with [days] training days. */
fun nextMilestone(days: Int): Int? = MILESTONES.firstOrNull { it > days }

/** The number of training days that [set] has just brought the [earlier] sets to, if it is a milestone. */
fun milestoneReached(earlier: List<WorkoutSet>, set: WorkoutSet, zone: ZoneId): Int? {
    val days = earlier.mapTo(mutableSetOf()) { dayOf(it.at, zone) }
    if (!days.add(dayOf(set.at, zone))) return null
    return days.size.takeIf { it in MILESTONES }
}
