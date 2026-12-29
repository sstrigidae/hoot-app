package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

val URGE_TIMER: Duration = Duration.ofMinutes(10)

/** Counted from the time of the urge, so nothing that happens to the screen or the app moves it. */
fun urgeRemaining(at: Instant, now: Instant): Duration =
    (URGE_TIMER - Duration.between(at, now)).coerceIn(Duration.ZERO, URGE_TIMER)
