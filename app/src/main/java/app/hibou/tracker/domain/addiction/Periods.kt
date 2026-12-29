package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

/** A stretch without a relapse. [end] is the relapse that closed it, null for the current one. */
data class Period(val start: Instant, val end: Instant?) {
    /** Zero rather than negative when the clock has been set back. */
    fun duration(now: Instant): Duration = Duration.between(start, end ?: now).coerceAtLeast(Duration.ZERO)
}

/** Periods from oldest to newest, the last one still going. The [relapses] may come in any order. */
fun periods(startAt: Instant, relapses: List<Instant>): List<Period> {
    val ends = relapses.sorted()
    return (listOf(startAt) + ends).zip(ends + null, ::Period)
}
