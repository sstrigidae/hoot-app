package app.hibou.tracker.domain.addiction

import app.hibou.tracker.domain.sport.dayOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A stretch without a relapse. [end] is the relapse that closed it, null for the current one. */
data class Period(val start: Instant, val end: Instant?) {
    /** Zero rather than negative when the clock has been set back. */
    fun duration(now: Instant): Duration = Duration.between(start, end ?: now).coerceAtLeast(Duration.ZERO)
}

/** The taps of one day, which starts at 4:00, from the oldest. Together they are one relapse. */
data class RelapseDay(val date: LocalDate, val times: List<Instant>)

/** The days with a relapse, from the oldest. The [relapses] may come in any order. */
fun relapseDays(relapses: List<Instant>, zone: ZoneId): List<RelapseDay> =
    relapses.sorted().groupBy { dayOf(it, zone) }.map { (date, times) -> RelapseDay(date, times) }

/** Which tap of its day one at [now] would be, null if it would be the first. */
fun repeatTapNumber(relapses: List<Instant>, now: Instant, zone: ZoneId): Int? =
    relapseDays(relapses, zone).find { it.date == dayOf(now, zone) }?.let { it.times.size + 1 }

/**
 * Periods from oldest to newest, the last one still going. A period ends at the first tap of a day and the
 * next one starts at the last tap of it, so the time between them is in neither.
 */
fun periods(startAt: Instant, relapses: List<Instant>, zone: ZoneId): List<Period> {
    val days = relapseDays(relapses, zone)
    val starts = listOf(startAt) + days.map { it.times.last() }
    return starts.zip(days.map { it.times.first() } + null, ::Period)
}
