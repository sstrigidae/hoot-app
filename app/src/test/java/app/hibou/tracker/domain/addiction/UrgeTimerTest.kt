package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrgeTimerTest {
    private val at = Instant.parse("2020-01-01T08:00:00Z")

    @Test
    fun countsDownFromTheTimeOfTheUrge() {
        assertEquals(Duration.ofMinutes(10), urgeRemaining(at, at))
        assertEquals(Duration.ofSeconds(1), urgeRemaining(at, at + Duration.ofSeconds(599)))
    }

    @Test
    fun staysAtZeroAfterTheTenMinutes() {
        assertEquals(Duration.ZERO, urgeRemaining(at, at + Duration.ofMinutes(10)))
        assertEquals(Duration.ZERO, urgeRemaining(at, at + Duration.ofDays(1)))
    }

    @Test
    fun aClockSetBackNeverGivesMoreThanTenMinutes() {
        assertEquals(Duration.ofMinutes(10), urgeRemaining(at, at - Duration.ofHours(1)))
    }

    private val second = Duration.ofSeconds(1)
    private val hours3 = Duration.ofHours(3)
    private val time = Instant.parse("2020-01-01T12:00:00Z")

    @Test
    fun anotherTapIsTheSameUrgeForLessThanTenMinutes() {
        assertTrue(isUrgeGoing(time, emptyList(), time))
        assertTrue(isUrgeGoing(time, emptyList(), time + Duration.ofMinutes(10) - second))
        assertFalse(isUrgeGoing(time, emptyList(), time + Duration.ofMinutes(10)))
        assertFalse(isUrgeGoing(time, emptyList(), time - second))
    }

    @Test
    fun afterARelapseAnotherTapIsANewUrge() {
        val now = time + Duration.ofMinutes(1)

        assertFalse(isUrgeGoing(time, listOf(time), now))
        assertFalse(isUrgeGoing(time, listOf(time + second), now))
        assertTrue(isUrgeGoing(time, listOf(time - second), now))
    }

    @Test
    fun aRelapseUpToThreeHoursAfterIsTheOutcome() {
        val now = time + Duration.ofDays(1)

        assertEquals(UrgeOutcome.RELAPSED, urgeOutcome(time, listOf(time), now))
        assertEquals(UrgeOutcome.RELAPSED, urgeOutcome(time, listOf(time + hours3), now))
        assertEquals(UrgeOutcome.RESISTED, urgeOutcome(time, listOf(time + hours3 + second), now))
        assertEquals(UrgeOutcome.RESISTED, urgeOutcome(time, listOf(time - second), now))
    }

    @Test
    fun withoutARelapseTheOutcomeIsKnownOnlyAfterThreeHours() {
        assertNull(urgeOutcome(time, emptyList(), time + hours3))
        assertEquals(UrgeOutcome.RESISTED, urgeOutcome(time, emptyList(), time + hours3 + second))
        // Known at once when there is a relapse.
        assertEquals(UrgeOutcome.RELAPSED, urgeOutcome(time, listOf(time + second), time + second))
    }

    @Test
    fun theQuestionIsAskedFromTheEndOfTheTimerForUpToTwelveHours() {
        fun asks(passed: Duration) = asksAboutUrge(time, emptyList(), time + passed)

        assertFalse(asks(Duration.ofMinutes(10) - second))
        assertTrue(asks(Duration.ofMinutes(10)))
        assertTrue(asks(Duration.ofHours(12) - second))
        assertFalse(asks(Duration.ofHours(12)))
    }

    @Test
    fun anyRelapseSinceTheUrgeEndsTheQuestion() {
        val now = time + Duration.ofHours(5)

        assertFalse(asksAboutUrge(time, listOf(time), now))
        assertFalse(asksAboutUrge(time, listOf(time + hours3 + second), now))
        assertTrue(asksAboutUrge(time, listOf(time - second), now))
    }

    @Test
    fun theQuestionChangesAtTenMinutesAndTwelveHours() {
        assertEquals(600_000L, untilUrgeQuestionChanges(time, time))
        assertEquals(1_000L, untilUrgeQuestionChanges(time, time + Duration.ofHours(12) - second))
        assertNull(untilUrgeQuestionChanges(time, time + Duration.ofHours(12)))
    }
}
