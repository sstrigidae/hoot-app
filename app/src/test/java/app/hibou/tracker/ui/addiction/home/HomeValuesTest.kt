package app.hibou.tracker.ui.addiction.home

import java.time.Duration
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeValuesTest {
    @Test
    fun hoursAndMinutesAreTheRestOfTheDay() {
        assertEquals("07:32", hoursMinutes(Duration.ofDays(124).plusHours(7).plusMinutes(32).plusSeconds(59)))
        assertEquals("00:00", hoursMinutes(Duration.ZERO))
    }

    @Test
    fun daysHaveOneDecimalOfTheLanguage() {
        val duration = Duration.ofHours(58)

        assertEquals("2.4", decimalDays(duration, Locale.ENGLISH))
        assertEquals("2,4", decimalDays(duration, Locale.forLanguageTag("uk")))
    }

    @Test
    fun tapsPerDayHaveOneDecimalAndADashWithoutRelapseDays() {
        assertEquals("1,5", oneDecimal(1.5, Locale.forLanguageTag("uk")))
        assertEquals("2.0", oneDecimal(2.0, Locale.ENGLISH))
        assertEquals("–", oneDecimal(null, Locale.ENGLISH))
    }

    @Test
    fun theFlaskShowsTheShareOfTheBestStreak() {
        assertEquals(0.25f, flaskLevel(Duration.ofDays(3), Duration.ofDays(12)))
        assertEquals(1f, flaskLevel(Duration.ofDays(12), Duration.ofDays(12)))
        assertEquals(1f, flaskLevel(Duration.ZERO, Duration.ZERO))
    }

    @Test
    fun theNextCountIsAtTheNextMinuteOfTheStreak() {
        assertEquals(60_000, untilNextMinute(Duration.ZERO))
        assertEquals(40_000, untilNextMinute(Duration.ofMinutes(5).plusSeconds(20)))
    }

    @Test
    fun fewerRelapsesAndLongerPeriodsAreForTheBetter() {
        assertEquals(Trend(up = false, good = true), trend(1.0, 3.0, moreIsBetter = false))
        assertEquals(Trend(up = true, good = false), trend(3.0, 1.0, moreIsBetter = false))
        assertEquals(Trend(up = true, good = true), trend(3.0, 1.0, moreIsBetter = true))
        assertEquals(Trend(up = false, good = false), trend(1.0, 3.0, moreIsBetter = true))
    }

    @Test
    fun noChangeOrNoDataHasNoTrend() {
        assertNull(trend(2.0, 2.0, moreIsBetter = false))
        assertNull(trend(null, 2.0, moreIsBetter = true))
        assertNull(trend(2.0, null, moreIsBetter = true))
        // Both are shown as 1,9 days.
        val day = Duration.ofDays(1).toMillis()
        assertEquals(
            tenthsOfDays(Duration.ofMillis(day * 188 / 100)),
            tenthsOfDays(Duration.ofMillis(day * 192 / 100)),
            0.0,
        )
    }
}
