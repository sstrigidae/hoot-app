package app.hibou.tracker.domain.sport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DayTest {
    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun day(utc: String, zone: ZoneId = kyiv) = dayOf(Instant.parse(utc), zone)

    private fun date(text: String) = LocalDate.parse(text)

    @Test
    fun dayStartsAtFour() {
        // 03:59:59 and 04:00:00 in Kyiv, UTC+2.
        assertEquals(date("2021-01-09"), day("2021-01-10T01:59:59Z"))
        assertEquals(date("2021-01-10"), day("2021-01-10T02:00:00Z"))
    }

    @Test
    fun midnightBelongsToPreviousDayAcrossMonthAndYear() {
        assertEquals(date("2020-12-31"), day("2020-12-31T22:00:00Z"))
    }

    @Test
    fun zoneDecidesTheDay() {
        assertEquals(date("2021-01-10"), day("2021-01-10T02:00:00Z"))
        assertEquals(date("2021-01-09"), day("2021-01-10T02:00:00Z", ZoneId.of("UTC")))
    }

    @Test
    fun springForwardSkippingToFour() {
        // Kyiv, 2021-03-28: 02:59:59 is followed by 04:00:00.
        assertEquals(date("2021-03-27"), day("2021-03-28T00:59:59Z"))
        assertEquals(date("2021-03-28"), day("2021-03-28T01:00:00Z"))
    }

    @Test
    fun springForwardBeforeFour() {
        // Warsaw, 2021-03-28: 02:00 jumps to 03:00, so 04:00 comes an hour early in real time.
        val warsaw = ZoneId.of("Europe/Warsaw")
        assertEquals(date("2021-03-27"), day("2021-03-28T01:59:59Z", warsaw))
        assertEquals(date("2021-03-28"), day("2021-03-28T02:00:00Z", warsaw))
    }

    @Test
    fun fallBackRepeatingTheHourBeforeFour() {
        // Kyiv, 2021-10-31: at 04:00 summer time clocks return to 03:00.
        assertEquals(date("2021-10-30"), day("2021-10-31T00:59:59Z"))
        assertEquals(date("2021-10-30"), day("2021-10-31T01:00:00Z"))
        assertEquals(date("2021-10-30"), day("2021-10-31T01:59:59Z"))
        assertEquals(date("2021-10-31"), day("2021-10-31T02:00:00Z"))
    }

    @Test
    fun fallBackBeforeFour() {
        // Warsaw, 2021-10-31: 03:00 returns to 02:00, so 04:00 comes an hour late in real time.
        val warsaw = ZoneId.of("Europe/Warsaw")
        assertEquals(date("2021-10-30"), day("2021-10-31T02:59:59Z", warsaw))
        assertEquals(date("2021-10-31"), day("2021-10-31T03:00:00Z", warsaw))
    }
}
