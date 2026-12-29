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
