package app.hibou.tracker.ui.addiction.home

import java.time.Duration
import java.util.Locale
import org.junit.Assert.assertEquals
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
}
