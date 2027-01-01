package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import app.hibou.tracker.domain.addiction.Scene
import app.hibou.tracker.domain.addiction.branchShape
import app.hibou.tracker.domain.addiction.journey
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

        assertEquals(60f, tagY(53f, wide), 0.001f)
        assertEquals(60f, tagY(40f, wide), 0.001f)
        // Already under it.
        assertEquals(57f, tagY(57f, wide), 0.001f)
        // A narrow label ends left of the tag, 4 away at least.
        assertEquals(40f, tagY(40f, wide.copy(right = 118f)), 0.001f)
        assertEquals(60f, tagY(40f, wide.copy(right = 119f)), 0.001f)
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
    fun skyAndSpaceShowTheWholeTreeWithTheOwlOnTheCrownForNow() {
        for (streak in listOf(45.0, 400.0)) {
            val tree = asTree(journey(streak, null))

            assertEquals(Scene.TREE, tree.scene)
            assertEquals(listOf(0L, 1, 3, 7, 14, 30), tree.marks)
            assertEquals(1.0, tree.level, 0.0)
            assertEquals(30L, tree.top)
            assertFalse(tree.newRecord || tree.topIsRecord)
            assertNull(tree.recordAbove)
            assertEquals(Offset(20f, 28f), owlSeat(tree))
        }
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
}
