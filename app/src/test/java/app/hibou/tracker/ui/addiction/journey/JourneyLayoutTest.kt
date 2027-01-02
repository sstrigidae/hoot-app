package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import app.hibou.tracker.domain.addiction.Planet
import app.hibou.tracker.domain.addiction.branchShape
import app.hibou.tracker.domain.addiction.journey
import app.hibou.tracker.domain.addiction.planet
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyLayoutTest {
    private fun days(count: Long) = Duration.ofDays(count)

    @Test
    fun platformsAreEquallyApartBetweenTheTopPadAndTheBase() {
        assertEquals(256f, levelY(0.0, 40f), 0.001f)
        assertEquals(148f, levelY(0.5, 40f), 0.001f)
        assertEquals(40f, levelY(1.0, 40f), 0.001f)
        assertEquals(256f, levelY(0.0, 66f), 0.001f)
        assertEquals(161f, levelY(0.5, 66f), 0.001f)
        assertEquals(66f, levelY(1.0, 66f), 0.001f)
    }

    @Test
    fun aRecordOfALaterSceneNeedsMoreRoomAtTheTop() {
        assertEquals(40f, topPad(journey(12.0, days(21))))
        assertEquals(66f, topPad(journey(29.0, days(45))))
    }

    @Test
    fun theTagMovesBelowALabelItWouldCover() {
        val wide = Rect(TOP_LABEL_X, 11f, 149f, 44f)

        assertEquals(60f, tagY(53f, wide, 40f), 0.001f)
        assertEquals(60f, tagY(40f, wide, 40f), 0.001f)
        // Already under it.
        assertEquals(57f, tagY(57f, wide, 40f), 0.001f)
        // A narrow label ends left of the tag, 4 away at least.
        assertEquals(40f, tagY(40f, wide.copy(right = 118f), 40f), 0.001f)
        assertEquals(60f, tagY(40f, wide.copy(right = 119f), 40f), 0.001f)
        // A wider tag starts further left.
        assertEquals(60f, tagY(40f, wide.copy(right = 118f), 52f), 0.001f)
    }

    @Test
    fun theTagIsAsWideAsItsTextAndAtLeast40() {
        assertEquals(40f, tagWidth(20f), 0.001f)
        assertEquals(52f, tagWidth(40f), 0.001f)
    }

    @Test
    fun theOwlSitsAtTheBaseOnABranchOrOnTheCrown() {
        // Before the first mark.
        assertEquals(Offset(40f, 284f), owlSeat(journey(0.5, null)))
        // Marks 0, 1, 3, 7, 14, 21: it is on the branch of 3, the second of five steps.
        assertEquals(Offset(40f, levelY(0.4, 40f) + 3), owlSeat(journey(5.0, days(21))))
        // A beaten record: 14 is the fourth of the five steps up to 30.
        assertEquals(Offset(40f, levelY(0.8, 40f) + 3), owlSeat(journey(25.0, days(21))))
        // The record is a mark and it is reached again.
        assertEquals(Offset(20f, 28f), owlSeat(journey(14.2, Duration.ofDays(14).plusHours(12))))
    }

    @Test
    fun aMarkNumberKeepsClearOfTheTagAndItsPlatform() {
        // Right of the planet, ending at 103, before the round end of a stem at 108.
        assertEquals(73f, markX(105f, 30f, 100f, 95f, 108f, 50f, 12f), 0.001f)
        // It would land on the planet, so it goes left of it.
        assertEquals(30f, markX(98f, 30f, 100f, 95f, 108f, 76f, 12f), 0.001f)
        // The ring reaches further, on both sides.
        assertEquals(21.6f, markX(98f, 30f, 100f, 95f, 108f, 76f, planetHalf(Planet.RINGED, 12f)), 0.001f)
        // A cloud of 58 is treated the same.
        assertEquals(20f, markX(105f, 17f, 156f, 151f, 120f, 70f, 29f), 0.001f)
        // No room on the other side, so it stays on the platform.
        assertEquals(91f, markX(104f, 24f, 74f, 69f, 120f, 60f, 38f), 0.001f)
    }

    @Test
    fun aMarkNumberMovesForTheTagWhereItIsDrawn() {
        val tag = tagY(94f, Rect(99f, 19f, 150f, 96f), 40f)
        assertEquals(112f, tag, 0.001f)

        // At the planned height the tag would be in the way of the number, moved down it is not.
        assertEquals(30f, markX(98f, 30f, 100f, 94f, 122f, 76f, 12f), 0.001f)
        assertEquals(98f, markX(98f, 30f, 100f, 120f, 122f, 76f, 12f), 0.001f)
        // And the other way round.
        assertEquals(30f, markX(98f, 30f, 120f, tag, 122f, 76f, 12f), 0.001f)
    }

    @Test
    fun theCloudsOfTheMarksHaveTheirOwnPlaces() {
        assertEquals(70f, cloudX(90))
        assertEquals(60f, cloudX(180))
    }

    @Test
    fun theYearsHaveTheirOwnPlanets() {
        assertEquals(
            listOf(Planet.MOON, Planet.OLIVE, Planet.RINGED, Planet.CLAY),
            listOf(365L, 730, 1095, 1460).map(::planet),
        )
        assertEquals(listOf(58f, 66f, 50f, 76f), listOf(365L, 730, 1095, 1460).map(::planetX))
    }

    @Test
    fun after1100DaysTheLowCloudIsTheBaseUnderAtMost4Planets() {
        val space = journey(1100.0, null)

        assertEquals(listOf(180L, 365, 730, 1095, 1460), space.marks)
        // On the planet of 1095, the third of four steps.
        assertEquals(Offset(planetX(1095) - 14, levelY(0.75, 40f) + 2), owlSeat(space))
    }

    @Test
    fun theOwlSitsOnACloudOrAPlanet() {
        // Marks 30, 90, 180.
        assertEquals(Offset(38f, 264f), owlSeat(journey(45.0, null)))
        assertEquals(Offset(56f, 146f), owlSeat(journey(100.0, null)))
        assertEquals(Offset(38f, 264f), owlSeat(journey(200.0, null)))
        // A planet is the base when the record is years ahead of the streak.
        val old = journey(800.0, days(2000))
        assertEquals(730L, old.marks.first())
        assertEquals(Offset(38f, 262f), owlSeat(old))
    }

    @Test
    fun theBranchOfAMarkHasItsOwnShape() {
        val lengths = listOf(1L, 3, 7, 14, 90).map { BRANCHES[branchShape(it)].length }

        assertEquals(listOf(60f, 70f, 56f, 66f, 60f), lengths)
    }

    @Test
    fun mixTakesTheShareOfTheSecondColour() {
        val bark = Color(0xFF5A3520)
        val surface = Color(0xFFFFFCF7)

        assertEquals(bark, mix(bark, surface, 0f))
        assertEquals(surface, mix(bark, surface, 1f))
        assertEquals(Color(0xFFBDACA1), mix(bark, surface, 0.6f))
    }

    @Test
    fun onlyTheDotsOnTheCrownOfTheSkyNeedARing() {
        val dots = (0..20).map { 256f - 11 * it }

        assertEquals(listOf(245f, 234f, 223f, 212f, 201f, 190f), dots.filter { overSkyCrown(14f, it, 2.2f) })
    }
}
