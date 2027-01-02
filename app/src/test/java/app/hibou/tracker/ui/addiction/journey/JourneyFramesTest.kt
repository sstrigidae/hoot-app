package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import app.hibou.tracker.domain.addiction.Animation
import app.hibou.tracker.domain.addiction.Scene
import app.hibou.tracker.domain.addiction.journey
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyFramesTest {
    private fun seats(animation: Animation, days: Double, record: Duration? = null, fromBottom: Boolean = false) =
        frames(animation).map {
            val now = journey(days, record)
            frameSeat(it, if (it.before) sceneBefore(now, days, record) else now, fromBottom)
        }

    @Test
    fun everyAnimationLastsAsInTheDesign() {
        val millis = Animation.entries.associateWith { animation -> frames(animation).sumOf { it.millis } }

        assertEquals(
            mapOf(
                Animation.BRANCH to 2520L,
                Animation.TAKE_OFF to 3200L,
                Animation.CLOUD to 2450L,
                Animation.TO_SPACE to 3050L,
                // Task 113.
                Animation.MOON to 0L,
                Animation.PLANET to 2450L,
            ),
            millis,
        )
        assertEquals(180L, TAP.millis)
    }

    @Test
    fun theOwlHopsFromTheBranchUnderTheNewOne() {
        // Marks 0, 1, 3, 7, 14, 21.
        val three = Offset(40f, levelY(0.6, 40f) + 3)
        val four = Offset(40f, levelY(0.8, 40f) + 3)

        assertEquals(
            listOf(three, Offset(46f, four.y - 12), four),
            seats(Animation.BRANCH, 14.1, Duration.ofDays(21)),
        )
    }

    @Test
    fun inANewPeriodItHopsFromTheBottomOfTheTree() {
        val seats = seats(Animation.BRANCH, 14.1, Duration.ofDays(21), fromBottom = true)

        assertEquals(Offset(40f, 284f), seats[0])
        assertEquals(Offset(46f, levelY(0.8, 40f) + 3 - 12), seats[1])
    }

    @Test
    fun betweenTwoCloudsAndTwoPlanetsIsAboveTheHigherOne() {
        // Marks 30, 90, 180: from the low cloud.
        val cloud = seats(Animation.CLOUD, 90.5)
        assertEquals(Offset((38f + 56f) / 2 + 6, levelY(0.5, 40f) - 2 - 20), cloud[1])

        // Marks 180, 365, 730, 1095: from the Moon.
        val planet = seats(Animation.PLANET, 730.5)
        assertEquals(planet[2].y - 18, planet[1].y, 0.001f)
        assertEquals((planet[0].x + planet[2].x) / 2 + 6, planet[1].x, 0.001f)
        assertEquals(Offset(planetX(365) - 14, levelY(1.0 / 3, 40f) + 2), planet[0])
    }

    @Test
    fun theTakeOffLeavesTheTreeForTheSky() {
        val before = sceneBefore(journey(30.2, null), 30.2, null)

        assertEquals(Scene.TREE, before.scene)
        assertEquals(listOf(0L, 1, 3, 7, 14, 30), before.marks)
        assertEquals(
            listOf(
                Offset(40f, levelY(0.8, 40f) + 3),
                Offset(20f, 28f),
                Offset(36f, -2f),
                Offset(60f, 226f),
                Offset(38f, 264f),
            ),
            seats(Animation.TAKE_OFF, 30.2),
        )
    }

    @Test
    fun theFlightToSpaceLeavesTheSkyFromTheCloudOf90() {
        val before = sceneBefore(journey(180.2, null), 180.2, null)

        assertEquals(Scene.SKY, before.scene)
        assertEquals(listOf(30L, 90, 180), before.marks)
        assertEquals(
            listOf(
                Offset(56f, levelY(0.5, 40f) - 2),
                Offset(cloudX(180) - 14, 38f),
                Offset(100f, 6f),
                Offset(60f, 222f),
                Offset(38f, 264f),
            ),
            seats(Animation.TO_SPACE, 180.2),
        )
    }

    @Test
    fun aTapLiftsTheOwlBy6() {
        val journey = journey(5.0, null)

        assertEquals(owlSeat(journey) - Offset(0f, 6f), frameSeat(TAP, journey, false))
    }
}
