package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsTest {
    // A Tuesday.
    private val start = Instant.parse("2021-06-01T00:00:00Z")
    private val now = Instant.parse("2021-09-01T00:00:00Z")

    private val triggers = listOf(
        Trigger(1, BuiltinTrigger.BOREDOM, null, hidden = false),
        Trigger(2, BuiltinTrigger.STRESS, null, hidden = true),
        Trigger(3, BuiltinTrigger.ALCOHOL, null, hidden = false),
    )

    private fun at(day: Int, hour: Int): Instant = start + Duration.ofDays(day.toLong()) + Duration.ofHours(hour.toLong())

    private fun distributions(
        relapses: List<Instant>,
        marked: List<Set<Long>> = emptyList(),
        urges: List<Urge> = emptyList(),
        zone: ZoneId = ZoneOffset.UTC,
        present: Instant = now,
    ): Distributions {
        val ofRelapses = relapses.mapIndexed { index, time ->
            HistoryEntry.OfRelapse(Relapse(index.toLong(), time, null), null, marked.getOrElse(index) { emptySet() }, 1)
        }
        val entries = ofRelapses + urges.map { HistoryEntry.OfUrge(it) }
        return distributions(History(start, entries.sortedByDescending { it.at }, triggers), present, zone)
    }

    private fun urge(time: Instant, outcome: UrgeOutcome?) = Urge(time.epochSecond, 1, time, emptySet(), outcome)

    @Test
    fun hoursAreLocalAndTheDayStartsAtFour() {
        // 23:00 UTC on Tuesday is 02:00 on Wednesday three hours to the east.
        val data = distributions(listOf(at(0, 23)), zone = ZoneOffset.ofHours(3))

        assertEquals(List(24) { if (it == 2) 1 else 0 }, data.byHour)
        assertEquals(listOf(0, 1, 0, 0, 0, 0, 0), data.byWeekday)
        assertEquals(mapOf(LocalDate.of(2021, 6, 1) to 1), data.relapseDays)
    }

    @Test
    fun triggersAreCountedByRelapsesWithTheHiddenOnes() {
        val data = distributions(listOf(at(1, 0), at(2, 0), at(3, 0)), listOf(setOf(3, 2), setOf(2), emptySet()))

        assertEquals(listOf(TriggerCount(triggers[1], 2), TriggerCount(triggers[2], 1)), data.triggers)
    }

    @Test
    fun aDayIsOneRelapseWithTheHourOfItsFirstTapAndAllItsTriggers() {
        // 23:00 on Wednesday, then 00:00 and 01:00 of the same night.
        val data = distributions(listOf(at(1, 23), at(2, 0), at(2, 1)), listOf(setOf(1), setOf(1, 2), setOf(3)))

        assertEquals(1, data.relapses)
        assertEquals(List(24) { if (it == 23) 1 else 0 }, data.byHour)
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0), data.byWeekday)
        assertEquals(mapOf(LocalDate.of(2021, 6, 2) to 3), data.relapseDays)
        assertEquals(triggers.map { TriggerCount(it, 1) }, data.triggers)
        assertEquals(mapOf(1L to 1), data.byStreakDay)
    }

    @Test
    fun theThresholdsCountDays() {
        val sevenTapsInFourDays = (1..4).map { at(it, 12) } + (1..3).map { at(it, 13) }

        assertNull(insights(distributions(sevenTapsInFourDays)))
    }

    @Test
    fun theStreakDayIsFullDaysFromTheStartOfThePeriod() {
        // Periods of 23 hours, 25 hours, 2 days and exactly 5 days.
        val data = distributions(listOf(at(0, 23), at(2, 0), at(4, 0), at(9, 0)))

        assertEquals(listOf(0L, 1L, 2L, 5L), data.byStreakDay.keys.toList())
        assertEquals(listOf(1, 1, 1, 1), data.byStreakDay.values.toList())
        assertEquals(4, data.relapses)
        assertEquals(5, data.periods.size)
        assertNull(data.periods.last().end)
    }

    @Test
    fun urgeOutcomesAreTheAnswersAndThoseWithoutOneAreLeftOut() {
        val relapse = at(10, 12)
        val data = distributions(
            listOf(relapse),
            urges = listOf(
                // The relapses around do not matter.
                urge(relapse - Duration.ofHours(1), UrgeOutcome.RESISTED),
                urge(at(20, 0), UrgeOutcome.RELAPSED),
                urge(at(22, 0), UrgeOutcome.RESISTED),
                urge(relapse - Duration.ofMinutes(1), null),
            ),
        )

        assertEquals(4, data.urges)
        assertEquals(2, data.urgesResisted)
        assertEquals(1, data.urgesRelapsed)
    }

    @Test
    fun conclusionsNeedFiveRelapses() {
        val four = (1..4).map { at(it, 22) }

        assertNull(insights(distributions(four)))
        assertEquals(
            Insights(null, fromHour = 21, inHours = 5, streakDay = 1, onStreakDay = 5, namesRisk = false),
            insights(distributions(four + at(5, 22))),
        )
    }

    @Test
    fun theRiskIsNamedFromTwentyRelapses() {
        assertEquals(false, insights(distributions((1..19).map { at(it, 1) }))!!.namesRisk)
        assertEquals(true, insights(distributions((1..20).map { at(it, 1) }))!!.namesRisk)
    }

    @Test
    fun equalValuesGiveTheSameAnswerEveryTime() {
        // Two relapses each at 01:00 and 13:00, after 1 and after 3 days, with both triggers.
        val relapses = listOf(at(1, 13), at(4, 13), at(6, 1), at(9, 1), at(16, 7))

        val result = insights(distributions(relapses, listOf(setOf(3), setOf(1), setOf(3), setOf(1))))!!

        assertEquals(TriggerCount(triggers[0], 2), result.trigger)
        assertEquals(0, result.fromHour)
        assertEquals(2, result.inHours)
        assertEquals(1L, result.streakDay)
    }
}
