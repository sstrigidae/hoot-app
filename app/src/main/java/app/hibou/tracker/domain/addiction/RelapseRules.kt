package app.hibou.tracker.domain.addiction

import java.time.Instant
import java.time.temporal.ChronoUnit

sealed interface RelapseTimeError {
    /** The time has to be later than the [startAt] of the addiction. */
    data class NotAfterStart(val startAt: Instant) : RelapseTimeError

    /** Two relapses at one second would leave an empty period between them. */
    data object Taken : RelapseTimeError

    data object InFuture : RelapseTimeError
}

/**
 * Why a relapse cannot be at [at], or null if it can: any time after the start up to now, also between the
 * other [relapses]. When the time of an existing relapse is changed, [editing] is its old time, one of them.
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
    return when {
        time > now -> RelapseTimeError.InFuture
        time <= startAt -> RelapseTimeError.NotAfterStart(startAt)
        time in others -> RelapseTimeError.Taken
        else -> null
    }
}
