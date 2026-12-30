package app.hibou.tracker.domain

import kotlin.math.abs

private const val MIN_TREND_VALUES = 5
private const val SMOOTHING_REACH = 2
private const val FLAT_SHARE = 0.1

enum class TrendDirection { UP, DOWN, FLAT }

/**
 * The least squares line, one point for each value, or null with too few values. An unfinished last value
 * counts only when it lies above the line continued from the values before it.
 */
fun straightTrend(values: List<Double>, lastUnfinished: Boolean): List<Double>? {
    if (lastUnfinished && values.size > 1) {
        val finished = values.dropLast(1)
        val line = fit(finished)
        val continued = if (line.size < 2) line.last() else 2 * line.last() - line[line.lastIndex - 1]
        if (values.last() <= continued) return straightTrend(finished, lastUnfinished = false)
    }
    return if (values.size < MIN_TREND_VALUES) null else fit(values)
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
fun trendDirection(line: List<Double>): TrendDirection {
    val change = line.last() - line.first()
    return when {
        change == 0.0 || abs(change) < line.average() * FLAT_SHARE -> TrendDirection.FLAT
        change > 0 -> TrendDirection.UP
        else -> TrendDirection.DOWN
    }
}

private fun fit(values: List<Double>): List<Double> {
    val mean = values.average()
    val middle = values.lastIndex / 2.0
    val spread = values.indices.sumOf { (it - middle) * (it - middle) }
    val slope = if (spread == 0.0) 0.0 else values.indices.sumOf { (it - middle) * (values[it] - mean) } / spread
    return values.indices.map { mean + slope * (it - middle) }
}

private fun smooth(values: List<Double>): List<Double> = values.indices.map {
    values.subList(maxOf(0, it - SMOOTHING_REACH), minOf(values.size, it + SMOOTHING_REACH + 1)).average()
}
