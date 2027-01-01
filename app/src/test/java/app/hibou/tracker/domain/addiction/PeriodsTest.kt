package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PeriodsTest {
    private val zone = ZoneId.of("Europe/Kyiv")

    private fun at(local: String): Instant = LocalDateTime.parse(local).atZone(zone).toInstant()

    private val start = Instant.parse("2021-01-01T10:00:00Z")
    private val first = Instant.parse("2021-01-03T10:00:00Z")
    private val second = Instant.parse("2021-01-08T10:00:00Z")

    @Test
    fun withoutRelapsesThePeriodFromTheStartGoesOn() {
        assertEquals(listOf(Period(start, null)), periods(start, emptyList(), zone))
    }

    @Test
    fun eachPeriodStartsAtThePreviousRelapse() {
        assertEquals(
            listOf(Period(start, first), Period(first, second), Period(second, null)),
            periods(start, listOf(second, first), zone),
        )
    }

    @Test
    fun deletingARelapseJoinsItsNeighbours() {
        assertEquals(listOf(Period(start, second), Period(second, null)), periods(start, listOf(second), zone))
    }

    @Test
    fun durationRunsToTheEndOrToNow() {
        val now = second.plusSeconds(60)

        assertEquals(Duration.ofDays(2), Period(start, first).duration(now))
        assertEquals(Duration.ofMinutes(1), Period(second, null).duration(now))
    }

    @Test
    fun oneNightIsOneDayAndThePeriodsLeaveOutTheTimeBetweenItsTaps() {
        val evening = at("2021-01-03T23:00")
        val night = at("2021-01-04T01:00")

        assertEquals(
            listOf(RelapseDay(LocalDate.of(2021, 1, 3), listOf(evening, night))),
            relapseDays(listOf(night, evening), zone),
        )
        assertEquals(listOf(Period(start, evening), Period(night, null)), periods(start, listOf(night, evening), zone))
    }

    @Test
    fun theDayStartsAtFour() {
        val days = relapseDays(listOf(at("2021-01-04T03:59"), at("2021-01-04T04:00")), zone)

        assertEquals(listOf(LocalDate.of(2021, 1, 3), LocalDate.of(2021, 1, 4)), days.map { it.date })
    }

    @Test
    fun threeTapsAreOneRelapseAndThreeDaysInARowAreThree() {
        val oneDay = listOf("2021-01-03T10:00", "2021-01-03T15:00", "2021-01-03T22:00").map(::at)
        val threeDays = listOf("2021-01-03T10:00", "2021-01-04T10:00", "2021-01-05T10:00").map(::at)

        assertEquals(2, periods(start, oneDay, zone).size)
        assertEquals(4, periods(start, threeDays, zone).size)
    }

    @Test
    fun aTapAfterMidnightIsTheSecondOfTheSameDay() {
        assertEquals(2, repeatTapNumber(listOf(at("2021-01-03T23:00")), at("2021-01-04T01:00"), zone))
    }

    @Test
    fun theNumberOfAnOpenQuestionStartsOverAtFour() {
        val taps = listOf(at("2021-01-03T23:00"))

        assertEquals(2, repeatTapNumber(taps, at("2021-01-04T03:59"), zone))
        assertNull(repeatTapNumber(taps, at("2021-01-04T04:00"), zone))
        assertNull(repeatTapNumber(listOf(at("2021-01-04T03:59")), at("2021-01-04T04:00"), zone))
    }

    @Test
    fun theDayStartsAtFourByTheClockWhenItIsMoved() {
        fun dates(vararg times: String) = relapseDays(times.map(Instant::parse), zone).map { it.date.dayOfMonth }

        // Forward from 03:00 to 04:00 on 28 March: 02:59 and 04:00 are one minute apart.
        assertEquals(listOf(27, 28), dates("2021-03-28T00:59:00Z", "2021-03-28T01:00:00Z"))
        // Back from 04:00 to 03:00 on 31 October: 03:30 comes twice, both times before the day starts.
        assertEquals(listOf(30), dates("2021-10-31T00:30:00Z", "2021-10-31T01:30:00Z"))
        assertEquals(listOf(30, 31), dates("2021-10-31T01:30:00Z", "2021-10-31T02:00:00Z"))
    }

    @Test
    fun theDayIsThatOfTheTimeZone() {
        val taps = listOf("2021-01-03T22:00:00Z", "2021-01-04T03:00:00Z").map(Instant::parse)

        // 00:00 and 05:00 in Kyiv, 22:00 and 03:00 in UTC.
        assertEquals(1, relapseDays(taps, ZoneId.of("UTC")).size)
        assertEquals(2, relapseDays(taps, zone).size)
    }

    @Test
    fun negativeDurationIsZero() {
        assertEquals(Duration.ZERO, Period(second, null).duration(first))
    }
}
