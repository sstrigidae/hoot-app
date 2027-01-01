package app.hibou.tracker.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** [visible] places are on screen, and the straight trend is counted over [trend] of them. */
enum class ChartRange(val visible: Int, val trend: Int) { WEEK(7, 60), MONTH(30, 60), YEAR(12, 12) }

/** A day, or a month under its first day. Null is no value, which is not 0. */
data class Slot(val start: LocalDate, val value: Double?)

/**
 * What the chart shows for one right edge. The lines have one point for each slot, null where they are not drawn;
 * [straight] also covers the slots of its trend that are left of the visible ones.
 */
data class ChartView(
    val average: Double?,
    val previousAverage: Double?,
    val best: Double?,
    val straight: StraightTrend?,
    val smoothed: List<Double?>?,
)

/**
 * The places from the first day with data up to [today], at least [ChartRange.visible] of them. Before that
 * day the value is null, after it [empty] where there is no data. A month is its days put together by [merge].
 * [today] is the `dayOf` the current moment, which begins at four, not the calendar date.
 */
fun chartSlots(
    byDay: Map<LocalDate, Double>,
    range: ChartRange,
    today: LocalDate,
    empty: Double?,
    merge: (List<Double>) -> Double,
): List<Slot> {
    val unit = if (range == ChartRange.YEAR) ChronoUnit.MONTHS else ChronoUnit.DAYS
    fun startOf(day: LocalDate) = if (range == ChartRange.YEAR) day.withDayOfMonth(1) else day

    val values = byDay.entries.groupBy({ startOf(it.key) }, { it.value }).mapValues { merge(it.value) }
    val last = startOf(today)
    val first = values.keys.minOrNull() ?: last
    val earliest = minOf(first, last.minus(range.visible - 1L, unit))
    return generateSequence(earliest) { it.plus(1, unit) }
        .takeWhile { it <= last }
        .map { Slot(it, values[it] ?: empty.takeIf { _ -> values.isNotEmpty() && it >= first }) }
        .toList()
}

/**
 * Everything that depends on the slot at the right edge, [end]. [lastUnfinished] is about the last of [slots]
 * and matters only while that one is at the edge: it is then left out of the average and the best.
 */
fun chartView(slots: List<Slot>, range: ChartRange, end: Int, lastUnfinished: Boolean): ChartView {
    val values = slots.map { it.value }
    val from = maxOf(0, end + 1 - range.visible)
    val visible = values.subList(from, end + 1).filterNotNull()
    val previous = values.subList(maxOf(0, from - range.visible), from).filterNotNull()
    val unfinished = lastUnfinished && end == slots.lastIndex
    val finished = values.subList(from, if (unfinished) end else end + 1).filterNotNull()

    val trendFrom = maxOf(0, end + 1 - range.trend)
    val straight = straightTrend(values.subList(trendFrom, end + 1), unfinished)
    val smoothed = smoothedTrend(visible, unfinished && values[end] != null)?.iterator()

    return ChartView(
        average = finished.takeIf { it.isNotEmpty() }?.average(),
        previousAverage = previous.takeIf { it.isNotEmpty() }?.average(),
        best = finished.maxOrNull(),
        straight = straight?.let { trend ->
            trend.copy(line = List(slots.size) { trend.line.getOrNull(it - trendFrom) })
        },
        smoothed = smoothed?.let { points ->
            List(slots.size) { if (it in from..end && values[it] != null && points.hasNext()) points.next() else null }
        },
    )
}
