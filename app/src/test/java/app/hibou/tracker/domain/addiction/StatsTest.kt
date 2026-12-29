package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val now = Instant.parse("2021-06-30T12:00:00Z")

    private fun ago(days: Long, hours: Long = 0): Instant = now - Duration.ofDays(days) - Duration.ofHours(hours)

    private fun days(count: Long) = Duration.ofDays(count)

    @Test
    fun withoutRelapsesTheCurrentStreakIsTheBest() {
        assertEquals(
            Stats(days(4), days(4), 4, Compared(0, 0), Compared(0, 0), Compared(null, null), listOf(days(4))),
            stats(ago(4), emptyList(), now),
        )
    }

    @Test
    fun bestStreakIsTheLongestPeriod() {
        val past = stats(ago(20), listOf(ago(8), ago(5)), now)

        assertEquals(days(5), past.currentStreak)
        assertEquals(days(12), past.bestStreak)
        assertEquals(days(9), stats(ago(12), listOf(ago(9)), now).bestStreak)
    }

    @Test
    fun cleanDaysAreFullDaysOfTheSummedPeriods() {
        // Two periods of a day and a half make three days, not two.
        assertEquals(3, stats(ago(3), listOf(ago(1, hours = 12)), now).cleanDays)
        assertEquals(0, stats(ago(0, hours = 23), emptyList(), now).cleanDays)
    }

    @Test
    fun startInTheFutureGivesZero() {
        val stats = stats(now.plusSeconds(3600), emptyList(), now)

        assertEquals(Duration.ZERO, stats.currentStreak)
        assertEquals(Duration.ZERO, stats.bestStreak)
        assertEquals(0, stats.cleanDays)
    }

    @Test
    fun relapsesAreCountedForTheLastDaysAndTheOnesBefore() {
        val stats = stats(ago(100), listOf(ago(61), ago(45), ago(20), ago(10), ago(3), now), now)

        assertEquals(Compared(2, 1), stats.relapses7Days)
        assertEquals(Compared(4, 1), stats.relapses30Days)
    }

    @Test
    fun relapseOnABorderIsCountedOnce() {
        val week = stats(ago(100), listOf(ago(14), ago(7)), now)
        assertEquals(Compared(0, 1), week.relapses7Days)

        val month = stats(ago(100), listOf(ago(60), ago(30)), now)
        assertEquals(Compared(0, 1), month.relapses30Days)
    }

    @Test
    fun averageTakesWholePeriodsThatEndedWithinTheDays() {
        // Periods: 50 days ending 40 days ago, 30 ending 10 days ago, 4 ending 6 days ago.
        val stats = stats(ago(90), listOf(ago(40), ago(10), ago(6)), now)

        assertEquals(Compared<Duration?>(days(17), days(50)), stats.averagePeriod30Days)
    }

    @Test
    fun currentPeriodIsNotInTheAverage() {
        assertEquals(Compared<Duration?>(null, days(10)), stats(ago(55), listOf(ago(45)), now).averagePeriod30Days)
    }

    @Test
    fun aRelapseInsertedBetweenOthersSplitsTheirPeriod() {
        val before = stats(ago(40), listOf(ago(35), ago(5)), now)
        val after = stats(ago(40), listOf(ago(35), ago(5), ago(15)), now)

        assertEquals(days(30), before.bestStreak)
        assertEquals(days(20), after.bestStreak)
        assertEquals(before.currentStreak, after.currentStreak)
        assertEquals(before.cleanDays, after.cleanDays)
        assertEquals(Compared<Duration?>(days(30), days(5)), before.averagePeriod30Days)
        // Periods of 20 and 10 days ended within the last 30 days.
        assertEquals(Compared<Duration?>(days(15), days(5)), after.averagePeriod30Days)
    }

    @Test
    fun changingOrDeletingARelapseChangesTheAverage() {
        fun average(vararg relapses: Instant) = stats(ago(20), relapses.toList(), now).averagePeriod30Days.last

        assertEquals(days(6), average(ago(14), ago(8)))
        assertEquals(days(8), average(ago(14), ago(4)))
        assertEquals(days(12), average(ago(8)))
    }

    @Test
    fun theRecentPeriodsAreTheLastEightWithTheCurrentOneLast() {
        val start = Instant.parse("2020-01-01T00:00:00Z")
        val relapses = (1..10L).map { start + Duration.ofDays(it * (it + 1) / 2) }

        val recent = stats(start, relapses, relapses.last() + Duration.ofHours(5)).recentPeriods

        assertEquals((4..10L).map(Duration::ofDays) + Duration.ofHours(5), recent)
        assertEquals(listOf(Duration.ofDays(2)), stats(start, emptyList(), start + Duration.ofDays(2)).recentPeriods)
    }
}
