package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyToPlayTest {
    private val start = Instant.parse("2020-01-01T12:00:00Z")
    private val seconds = start.epochSecond

    @Test
    fun withNothingStoredNothingIsPlayed() {
        assertEquals(null to Shown(seconds, 14), journeyToPlay(null, start, 14))
        assertEquals(null to Shown(seconds, 0), journeyToPlay(null, start, null))
    }

    @Test
    fun aNewMarkOfTheSamePeriodIsPlayed() {
        assertEquals(Animation.BRANCH to Shown(seconds, 1), journeyToPlay(Shown(seconds, 0), start, 1))
        assertEquals(Animation.BRANCH to Shown(seconds, 14), journeyToPlay(Shown(seconds, 7), start, 14))
        // The stored start has no fraction of a second.
        assertEquals(
            null to Shown(seconds, 14),
            journeyToPlay(Shown(seconds, 14), start.plusMillis(500), 14),
        )
    }

    @Test
    fun theSameOrASmallerMarkChangesNothing() {
        assertEquals(null to Shown(seconds, 14), journeyToPlay(Shown(seconds, 14), start, 14))
        assertEquals(null to Shown(seconds, 14), journeyToPlay(Shown(seconds, 14), start, 7))
        assertEquals(null to Shown(seconds, 14), journeyToPlay(Shown(seconds, 14), start, null))
    }

    @Test
    fun ofSeveralMissedMarksOnlyTheLastIsPlayedAlsoAcrossScenes() {
        val stored = Shown(seconds, 7)
        val animations = listOf<Long>(30, 90, 180, 365, 730, 1095).map { journeyToPlay(stored, start, it).first }
        assertEquals(
            listOf(
                Animation.TAKE_OFF, Animation.CLOUD, Animation.TO_SPACE,
                Animation.MOON, Animation.PLANET, Animation.PLANET,
            ),
            animations,
        )
    }

    @Test
    fun aRelapsePlaysNothingAndLaterTheMarksPlayAgain() {
        val relapse = start + Duration.ofDays(20)
        val (animation, shown) = journeyToPlay(Shown(seconds, 14), relapse, null)
        assertEquals(null to Shown(relapse.epochSecond, 0), animation to shown)
        assertEquals(Animation.BRANCH, journeyToPlay(shown, relapse, 1).first)
    }

    @Test
    fun aDeletedRelapsePlaysTheMarkOfTheLongerStreak() {
        val relapse = start + Duration.ofDays(190)
        val now = relapse + Duration.ofDays(10)
        val stored = Shown(relapse.epochSecond, 7)

        val period = periods(start, emptyList(), ZoneOffset.UTC).last()
        val reached = journey(period.duration(now).toDays().toDouble(), null).reached
        assertEquals(Animation.TO_SPACE to Shown(seconds, 180), journeyToPlay(stored, period.start, reached))
    }
}
