package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A value for the last days and for the same number of days before them. */
data class Compared<T>(val last: T, val before: T)

/** How many periods the home screen draws. */
const val RECENT_PERIODS = 8

data class Stats(
    val currentStreak: Duration,
    val bestStreak: Duration,
    val cleanDays: Long,
    val relapses7Days: Compared<Int>,
    val relapses30Days: Compared<Int>,
    /** Of the periods that ended within the 30 days, null if none did. */
    val averagePeriod30Days: Compared<Duration?>,
    /** The lengths of the last [RECENT_PERIODS] periods, the one going on last. */
    val recentPeriods: List<Duration>,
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
        recentPeriods = durations.takeLast(RECENT_PERIODS),
    )
}

/** How many relapses were marked with the [trigger]. */
data class TriggerCount(val trigger: Trigger, val relapses: Int)

/** What the charts of one addiction show. */
data class Distributions(
    /** From the oldest, the last one still going. */
    val periods: List<Period>,
    val relapseDays: Set<LocalDate>,
    /** Relapses in each of the 24 hours of the day, from midnight. */
    val byHour: List<Int>,
    /** Relapses on each day of the week, from Monday. */
    val byWeekday: List<Int>,
    /** The marked triggers only, the most frequent first. */
    val triggers: List<TriggerCount>,
    /** Relapses by the full days that the period they ended has lasted, in growing order of days. */
    val byStreakDay: Map<Long, Int>,
    /** With those without an answer. */
    val urges: Int,
    val urgesResisted: Int,
    val urgesRelapsed: Int,
) {
    val relapses get() = periods.size - 1
}

/** Hours and days of the week are those of the calendar in [zone]. */
fun distributions(history: History, now: Instant, zone: ZoneId): Distributions {
    val relapses = history.entries.filterIsInstance<HistoryEntry.OfRelapse>()
    val urges = history.entries.filterIsInstance<HistoryEntry.OfUrge>()
    val times = relapses.map { it.at }
    val periods = periods(history.startAt, times)
    val local = times.map { it.atZone(zone) }
    val hours = local.groupingBy { it.hour }.eachCount()
    val weekdays = local.groupingBy { it.dayOfWeek.value }.eachCount()
    val outcomes = urges.map { it.urge.outcome }
    return Distributions(
        periods = periods,
        relapseDays = local.mapTo(mutableSetOf()) { it.toLocalDate() },
        byHour = List(24) { hours[it] ?: 0 },
        byWeekday = List(7) { weekdays[it + 1] ?: 0 },
        // The sort is stable, so equal counts keep the order of the list of triggers.
        triggers = history.triggers
            .map { trigger -> TriggerCount(trigger, relapses.count { trigger.id in it.triggerIds }) }
            .filter { it.relapses > 0 }
            .sortedByDescending { it.relapses },
        byStreakDay = periods.filter { it.end != null }
            .groupingBy { it.duration(now).toDays() }
            .eachCount()
            .toSortedMap(),
        urges = urges.size,
        urgesResisted = outcomes.count { it == UrgeOutcome.RESISTED },
        urgesRelapsed = outcomes.count { it == UrgeOutcome.RELAPSED },
    )
}
