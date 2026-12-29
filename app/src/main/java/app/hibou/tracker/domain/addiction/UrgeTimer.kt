package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

val URGE_TIMER: Duration = Duration.ofMinutes(10)

/** Counted from the time of the urge, so nothing that happens to the screen or the app moves it. */
fun urgeRemaining(at: Instant, now: Instant): Duration =
    (URGE_TIMER - Duration.between(at, now)).coerceIn(Duration.ZERO, URGE_TIMER)

/**
 * Whether another tap means this same urge. After a relapse it is a new one, and so it is after the clock is
 * set back to before the urge.
 */
fun isUrgeGoing(at: Instant, relapses: List<Instant>, now: Instant): Boolean =
    at <= now && Duration.between(at, now) < URGE_TIMER && relapses.none { it >= at }

/** How long after an urge a relapse still counts as its outcome. */
val URGE_WINDOW: Duration = Duration.ofHours(3)

/** How long the home screen asks about the latest urge. */
val URGE_QUESTION: Duration = Duration.ofHours(12)

/** Computed from the relapses, never from what is stored with the urge. Null while it is not known yet. */
fun urgeOutcome(at: Instant, relapses: List<Instant>, now: Instant): UrgeOutcome? = when {
    relapses.any { it >= at && Duration.between(at, it) <= URGE_WINDOW } -> UrgeOutcome.RELAPSED
    Duration.between(at, now) > URGE_WINDOW -> UrgeOutcome.RESISTED
    else -> null
}

/** Whether the home screen offers to record a relapse after the latest urge. Any later relapse answers it. */
fun asksAboutUrge(at: Instant, relapses: List<Instant>, now: Instant): Boolean {
    val passed = Duration.between(at, now)
    return passed >= URGE_TIMER && passed < URGE_QUESTION && relapses.none { it >= at }
}

/** Milliseconds until [asksAboutUrge] can change by time alone, null if it never will. */
fun untilUrgeQuestionChanges(at: Instant, now: Instant): Long? =
    listOf(URGE_TIMER, URGE_QUESTION).map { Duration.between(now, at + it).toMillis() }.filter { it > 0 }.minOrNull()
