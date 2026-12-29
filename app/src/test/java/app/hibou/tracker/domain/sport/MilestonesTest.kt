package app.hibou.tracker.domain.sport

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MilestonesTest {
    private val start = Instant.parse("2020-01-01T12:00:00Z")

    private fun set(day: Int, hours: Long = 0) = WorkoutSet(
        exerciseId = "sample",
        at = start.plus(Duration.ofDays(day.toLong())).plus(Duration.ofHours(hours)),
        reps = 5,
    )

    private fun reached(days: Int, next: WorkoutSet) =
        milestoneReached(List(days) { set(it) }, next, ZoneOffset.UTC)

    @Test
    fun theTenthFiftiethAndHundredthDayGiveAMilestone() {
        for (milestone in listOf(10, 50, 100)) {
            assertEquals(milestone, reached(milestone - 1, set(milestone - 1)))
        }
    }

    @Test
    fun otherDaysGiveNone() {
        for (days in listOf(0, 8, 10, 100)) {
            assertNull(reached(days, set(days)))
        }
    }

    @Test
    fun theNextMilestoneIsTheFirstOneNotReached() {
        assertEquals(10, nextMilestone(9))
        assertEquals(50, nextMilestone(10))
        assertNull(nextMilestone(100))
    }

    @Test
    fun theSecondSetOfTheDayGivesNone() {
        assertNull(reached(10, set(9, hours = 1)))
    }

    @Test
    fun aSetBeforeFourBelongsToThePreviousDay() {
        assertNull(reached(9, set(9, hours = -9)))
        assertEquals(10, reached(9, set(9, hours = -8)))
    }
}
