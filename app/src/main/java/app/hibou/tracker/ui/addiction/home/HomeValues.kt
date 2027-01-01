package app.hibou.tracker.ui.addiction.home

import android.icu.text.MessageFormat
import java.time.Duration
import java.util.Locale

/** The part of the counter after the days, "07:32". */
internal fun hoursMinutes(streak: Duration): String =
    "%02d:%02d".format(Locale.ROOT, streak.toHoursPart(), streak.toMinutesPart())

internal const val NO_VALUE = "–"

/** A duration in days with one decimal, "2,4". */
internal fun decimalDays(duration: Duration, locale: Locale): String =
    oneDecimal(duration.toMillis() / Duration.ofDays(1).toMillis().toDouble(), locale)

/** "1,5", or a dash without a value. */
internal fun oneDecimal(value: Double?, locale: Locale): String =
    if (value == null) NO_VALUE else "%.1f".format(locale, value)

/** A value in tenths, as it is shown, so that equal texts are not a change. */
internal fun tenths(value: Double): Double = Math.round(value * 10).toDouble()

internal fun repeatTapText(pattern: String, number: Int, language: String): String {
    // The rules of the shown text: any other language gets the English one.
    val locale = if (language == "uk") Locale.forLanguageTag(language) else Locale.ENGLISH
    return MessageFormat(pattern, locale).format(arrayOf<Any>(number))
}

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
