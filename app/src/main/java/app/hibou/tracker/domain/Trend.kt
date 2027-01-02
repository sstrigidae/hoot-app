package app.hibou.tracker.domain

import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_TREND_VALUES = 5
private const val SMOOTHING_REACH = 2
private const val FLAT_SHARE = 0.1

enum class TrendDirection { UP, DOWN, FLAT }

/** [line] has one point for each value, null before the first value and after the last counted one. */
data class StraightTrend(val line: List<Double?>, val direction: TrendDirection)

/**
 * The least squares line over the places that have a value, or null with too few values. An unfinished last
 * value counts only when it lies above the line continued from the values before it.
 */
fun straightTrend(values: List<Double?>, lastUnfinished: Boolean): StraightTrend? {
    var points = values.withIndex().mapNotNull { (place, value) -> value?.let { IndexedValue(place, it) } }
    val unfinished = values.lastOrNull()
    if (lastUnfinished && unfinished != null && points.size > 1) {
        val finished = points.dropLast(1)
        if (unfinished <= fit(finished)(values.lastIndex)) points = finished
    }
    if (points.size < MIN_TREND_VALUES) return null
    val at = fit(points)
    val covered = points.first().index..points.last().index
    return StraightTrend(
        line = values.indices.map { if (it in covered) at(it) else null },
        direction = direction(at(covered.last) - at(covered.first), points.map { it.value }.average()),
    )
}

/** The change from [from] to [to] in percent of [from], or null when [from] is not above zero. */
fun percentChange(from: Double, to: Double): Int? = if (from <= 0) null else ((to - from) / from * 100).roundToInt()

/**
 * How far the line of [trend] moves from its left end to its right one, null when that is no change. A line
 * is not drawn below zero, so it falls by 100 percent at most.
 */
fun trendPercent(trend: StraightTrend): Int? {
    if (trend.direction == TrendDirection.FLAT) return null
    val points = trend.line.filterNotNull()
    return percentChange(points.first(), points.last())?.coerceAtLeast(-100)
}

/** [straightTrend] of values without gaps, as the points of the line alone. */
fun straightTrend(values: List<Double>, lastUnfinished: Boolean): List<Double>? {
    val gapless: List<Double?> = values
    return straightTrend(gapless, lastUnfinished)?.line?.filterNotNull()
}

/**
 * The averages of each value with its neighbours, or null with too few values. An unfinished last value
 * counts only when it raises the end of the line.
 */
fun smoothedTrend(values: List<Double>, lastUnfinished: Boolean): List<Double>? {
    if (lastUnfinished && values.size > 1) {
        val finished = values.dropLast(1)
        if (smooth(values).last() <= smooth(finished).last()) return smoothedTrend(finished, lastUnfinished = false)
    }
    return if (values.size < MIN_TREND_VALUES) null else smooth(values)
}

/** Where a [straightTrend] goes. A change under a tenth of the average value is none. */
fun trendDirection(line: List<Double>): TrendDirection = direction(line.last() - line.first(), line.average())

private fun direction(change: Double, average: Double) = when {
    change == 0.0 || abs(change) < average * FLAT_SHARE -> TrendDirection.FLAT
    change > 0 -> TrendDirection.UP
    else -> TrendDirection.DOWN
}

/** The line through [points] as a function of the place. */
private fun fit(points: List<IndexedValue<Double>>): (Int) -> Double {
    val mean = points.map { it.value }.average()
    val middle = points.map { it.index }.average()
    val spread = points.sumOf { (it.index - middle) * (it.index - middle) }
    val slope = if (spread == 0.0) 0.0 else points.sumOf { (it.index - middle) * (it.value - mean) } / spread
    return { mean + slope * (it - middle) }
}

private fun smooth(values: List<Double>): List<Double> = values.indices.map {
    values.subList(maxOf(0, it - SMOOTHING_REACH), minOf(values.size, it + SMOOTHING_REACH + 1)).average()
}
