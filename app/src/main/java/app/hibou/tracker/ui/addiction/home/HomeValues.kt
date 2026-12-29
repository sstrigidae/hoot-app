package app.hibou.tracker.ui.addiction.home

import java.time.Duration
import java.util.Locale

/** The part of the counter after the days, "07:32". */
internal fun hoursMinutes(streak: Duration): String =
    "%02d:%02d".format(Locale.ROOT, streak.toHoursPart(), streak.toMinutesPart())

/** A duration in days with one decimal, "2,4". */
internal fun decimalDays(duration: Duration, locale: Locale): String =
    "%.1f".format(locale, duration.toMillis() / Duration.ofDays(1).toMillis().toDouble())

/** How full the flask is, from 0 to 1. A current streak that is the best one fills it. */
internal fun flaskLevel(current: Duration, best: Duration): Float =
    if (current >= best) 1f else current.toMillis().toFloat() / best.toMillis()

/** How a value moved against the earlier one, and whether that is for the better. */
internal data class Trend(val up: Boolean, val good: Boolean)

/** Null when there is nothing to compare or no change. */
internal fun trend(last: Double?, before: Double?, moreIsBetter: Boolean): Trend? {
    if (last == null || before == null || last == before) return null
    val up = last > before
    return Trend(up, good = up == moreIsBetter)
}

/** A duration in tenths of a day, as it is shown, so that equal texts are not a change. */
internal fun tenthsOfDays(duration: Duration): Double =
    Math.round(duration.toMillis() * 10.0 / Duration.ofDays(1).toMillis()).toDouble()
