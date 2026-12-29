package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

/** A value for the last days and for the same number of days before them. */
data class Compared<T>(val last: T, val before: T)

data class Stats(
    val currentStreak: Duration,
    val bestStreak: Duration,
    val cleanDays: Long,
    val relapses7Days: Compared<Int>,
    val relapses30Days: Compared<Int>,
    /** Of the periods that ended within the 30 days, null if none did. */
    val averagePeriod30Days: Compared<Duration?>,
)

fun stats(startAt: Instant, relapses: List<Instant>, now: Instant): Stats {
    val periods = periods(startAt, relapses)
    val durations = periods.map { it.duration(now) }

    // Days are 24 hours back from now. A moment on the border belongs to the earlier stretch only.
    fun <T> compare(days: Long, value: (List<Period>) -> T): Compared<T> {
        fun endedWithin(from: Instant, to: Instant) =
            value(periods.filter { it.end != null && it.end > from && it.end <= to })

        val length = Duration.ofDays(days)
        val border = now - length
        return Compared(endedWithin(border, now), endedWithin(border - length, border))
    }

    fun average(ended: List<Period>): Duration? =
        if (ended.isEmpty()) {
            null
        } else {
            ended.fold(Duration.ZERO) { sum, period -> sum + period.duration(now) }.dividedBy(ended.size.toLong())
        }

    return Stats(
        currentStreak = durations.last(),
        bestStreak = durations.max(),
        cleanDays = durations.fold(Duration.ZERO, Duration::plus).toDays(),
        relapses7Days = compare(7) { it.size },
        relapses30Days = compare(30) { it.size },
        averagePeriod30Days = compare(30, ::average),
    )
}
