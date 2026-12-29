package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodsTest {
    private val start = Instant.parse("2021-01-01T10:00:00Z")
    private val first = Instant.parse("2021-01-03T10:00:00Z")
    private val second = Instant.parse("2021-01-08T10:00:00Z")

    @Test
    fun withoutRelapsesThePeriodFromTheStartGoesOn() {
        assertEquals(listOf(Period(start, null)), periods(start, emptyList()))
    }

    @Test
    fun eachPeriodStartsAtThePreviousRelapse() {
        assertEquals(
            listOf(Period(start, first), Period(first, second), Period(second, null)),
            periods(start, listOf(second, first)),
        )
    }

    @Test
    fun deletingARelapseJoinsItsNeighbours() {
        assertEquals(listOf(Period(start, second), Period(second, null)), periods(start, listOf(second)))
    }

    @Test
    fun durationRunsToTheEndOrToNow() {
        val now = second.plusSeconds(60)

        assertEquals(Duration.ofDays(2), Period(start, first).duration(now))
        assertEquals(Duration.ofMinutes(1), Period(second, null).duration(now))
    }

    @Test
    fun negativeDurationIsZero() {
        assertEquals(Duration.ZERO, Period(second, null).duration(first))
    }
}
