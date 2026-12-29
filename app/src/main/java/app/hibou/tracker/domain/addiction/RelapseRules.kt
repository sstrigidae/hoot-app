package app.hibou.tracker.domain.addiction

import java.time.Instant
import java.time.temporal.ChronoUnit

sealed interface RelapseTimeError {
    /** The time has to be later than [periodStart]. */
    data class NotAfterPeriodStart(val periodStart: Instant) : RelapseTimeError

    data object InFuture : RelapseTimeError
}

/**
 * Why a relapse cannot be at [at], or null if it can. When the time of an existing relapse is changed,
 * [editing] is its old time, one of [relapses]. It may move past later relapses, but not to or before
 * the start of the period it ended.
 */
fun relapseTimeError(
    at: Instant,
    startAt: Instant,
    relapses: List<Instant>,
    now: Instant,
    editing: Instant? = null,
): RelapseTimeError? {
    // The database keeps whole seconds.
    val time = at.truncatedTo(ChronoUnit.SECONDS)
    val others = if (editing == null) relapses else relapses - editing
    val periodStart = others.filter { editing == null || it < editing }.maxOrNull() ?: startAt
    return when {
        time > now -> RelapseTimeError.InFuture
        time <= periodStart -> RelapseTimeError.NotAfterPeriodStart(periodStart)
        // Two relapses at one second would leave an empty period between them.
        time in others -> RelapseTimeError.NotAfterPeriodStart(time)
        else -> null
    }
}
