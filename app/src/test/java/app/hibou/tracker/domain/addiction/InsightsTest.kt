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
            HistoryEntry.OfRelapse(Relapse(index.toLong(), time, null), Duration.ZERO, marked.getOrElse(index) { emptySet() })
        }
        val entries = ofRelapses + urges.map { HistoryEntry.OfUrge(it) }
        return distributions(History(start, entries.sortedByDescending { it.at }, triggers), present, zone)
    }

    private fun urge(time: Instant, stored: UrgeOutcome? = null) = Urge(time.epochSecond, 1, time, emptySet(), stored)

    @Test
    fun hoursAndWeekdaysAreLocalWithTheDayFromMidnight() {
        // 23:00 UTC on Tuesday is 02:00 on Wednesday three hours to the east.
        val data = distributions(listOf(at(0, 23)), zone = ZoneOffset.ofHours(3))

        assertEquals(List(24) { if (it == 2) 1 else 0 }, data.byHour)
        assertEquals(listOf(0, 0, 1, 0, 0, 0, 0), data.byWeekday)
        assertEquals(setOf(LocalDate.of(2021, 6, 2)), data.relapseDays)
    }

    @Test
    fun triggersAreCountedByRelapsesWithTheHiddenOnes() {
        val data = distributions(listOf(at(1, 0), at(2, 0), at(3, 0)), listOf(setOf(3, 2), setOf(2), emptySet()))

        assertEquals(listOf(TriggerCount(triggers[1], 2), TriggerCount(triggers[2], 1)), data.triggers)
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
    fun urgeOutcomesAreComputedAndTheUnknownOnesLeftOut() {
        val relapse = at(10, 12)
        val present = at(30, 0)
        val data = distributions(
            listOf(relapse),
            urges = listOf(
                urge(relapse - Duration.ofHours(1), stored = UrgeOutcome.RESISTED),
                urge(at(20, 0), stored = UrgeOutcome.RELAPSED),
                urge(at(25, 0)),
                // Less than three hours ago.
                urge(present - Duration.ofHours(1)),
            ),
            present = present,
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
