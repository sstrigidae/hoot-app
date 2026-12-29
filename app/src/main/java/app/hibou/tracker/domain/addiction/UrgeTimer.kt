package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

val URGE_TIMER: Duration = Duration.ofMinutes(10)

/** Counted from the time of the urge, so nothing that happens to the screen or the app moves it. */
fun urgeRemaining(at: Instant, now: Instant): Duration =
    (URGE_TIMER - Duration.between(at, now)).coerceIn(Duration.ZERO, URGE_TIMER)

/** How long an urge waits for an answer. */
private val URGE_OPEN: Duration = Duration.ofHours(12)

/**
 * Whether an urge still waits for its answer. Later it stays without one. After the clock is set back to
 * before the urge it does not count as open.
 */
fun isUrgeOpen(at: Instant, outcome: UrgeOutcome?, now: Instant): Boolean =
    outcome == null && at <= now && Duration.between(at, now) < URGE_OPEN
