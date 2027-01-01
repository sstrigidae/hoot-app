package app.hibou.tracker.domain.addiction

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyTest {
    private fun days(value: Long) = Duration.ofDays(value)

    private fun check(
        streak: Double,
        scene: Scene,
        marks: List<Long>,
        reached: Long?,
        level: Double,
        record: Duration? = null,
    ) {
        val journey = journey(streak, record)
        assertEquals("scene at $streak", scene, journey.scene)
        assertEquals("marks at $streak", marks, journey.marks)
        assertEquals("reached at $streak", reached, journey.reached)
        assertEquals("level at $streak", level, journey.level, 1e-9)
        assertEquals("top at $streak", marks.last(), journey.top)
    }

    @Test
    fun theMarksGoOnEveryFullYear() {
        assertEquals(emptyList<Long>(), journeyMarks(0))
        assertEquals(listOf<Long>(1, 3, 7, 14), journeyMarks(29))
        assertEquals(listOf<Long>(1, 3, 7, 14, 30, 90, 180, 365), journeyMarks(729))
        assertEquals(listOf<Long>(1, 3, 7, 14, 30, 90, 180, 365, 730, 1095), journeyMarks(1095))
    }

    @Test
    fun withoutARecordTheTopIsTheNextMark() {
        check(0.0, Scene.TREE, listOf(0, 1), null, 0.0)
        check(0.5, Scene.TREE, listOf(0, 1), null, 0.5)
        check(1.0, Scene.TREE, listOf(0, 1, 3), 1, 0.5)
        check(29.9, Scene.TREE, listOf(0, 1, 3, 7, 14, 30), 14, (4 + 15.9 / 16) / 5)
        check(30.0, Scene.SKY, listOf(30, 90), 30, 0.0)
        check(179.0, Scene.SKY, listOf(30, 90, 180), 90, (1 + 89.0 / 90) / 2)
        check(180.0, Scene.SPACE, listOf(180, 365), 180, 0.0)
        check(365.0, Scene.SPACE, listOf(180, 365, 730), 365, 0.5)
        check(1100.0, Scene.SPACE, listOf(180, 365, 730, 1095, 1460), 1095, (3 + 5.0 / 365) / 4)

        val journey = journey(12.0, null)
        assertEquals(false, journey.newRecord)
        assertEquals(false, journey.topIsRecord)
        assertEquals(null, journey.recordAbove)
    }

    @Test
    fun aRecordOfThisSceneIsItsTop() {
        check(12.0, Scene.TREE, listOf(0, 1, 3, 7, 14, 21), 7, (3 + 5.0 / 7) / 5, record = days(21))
        check(20.0, Scene.TREE, listOf(0, 1, 3, 7, 14, 30), 14, (4 + 6.0 / 16) / 5, record = days(30))
        check(60.0, Scene.SKY, listOf(30, 90, 120), 30, 0.25, record = days(120))
        check(400.0, Scene.SPACE, listOf(180, 365, 730, 760), 365, (1 + 35.0 / 365) / 3, record = days(760))

        val journey = journey(12.0, days(21))
        assertEquals(false, journey.newRecord)
        assertEquals(true, journey.topIsRecord)
        assertEquals(null, journey.recordAbove)
    }

    @Test
    fun aRecordUnderTheFirstMarkOfTheSceneGivesThatMarkAsTheTop() {
        fun check(streak: Double, record: Duration, marks: List<Long>, topIsRecord: Boolean) {
            val journey = journey(streak, record)
            assertEquals("marks at $streak", marks, journey.marks)
            assertEquals("top at $streak", marks.last(), journey.top)
            assertEquals("record label at $streak", topIsRecord, journey.topIsRecord)
            assertEquals(false, journey.newRecord)
        }
        val hours = Duration.ofHours(12)

        check(0.2, hours, listOf(0, 1), false)
        check(30.2, days(30) + hours, listOf(30, 90), false)
        check(180.2, days(180) + hours, listOf(180, 365), false)
        // The first mark itself is a record.
        check(0.2, days(1) + hours, listOf(0, 1), true)
        check(40.0, days(90), listOf(30, 90), true)
        check(200.0, days(365), listOf(180, 365), true)
        // Above the base is enough, the first mark need not be passed.
        check(40.0, days(50), listOf(30, 50), true)
        check(200.0, days(250), listOf(180, 250), true)
        assertEquals(0.2, journey(0.2, hours).level, 1e-9)
    }

    @Test
    fun aRecordOfALaterSceneIsShownAbove() {
        val tree = journey(20.0, days(120))
        assertEquals(listOf<Long>(0, 1, 3, 7, 14, 30), tree.marks)
        assertEquals(30, tree.top)
        assertEquals(false, tree.topIsRecord)
        assertEquals(120L, tree.recordAbove)
        assertEquals(false, tree.newRecord)

        // Half a day over the last mark of a scene is already the next one.
        val hours = Duration.ofHours(12)
        for ((streak, mark) in listOf(20.0 to 30L, 150.0 to 180L)) {
            val journey = journey(streak, days(mark) + hours)
            assertEquals(mark, journey.top)
            assertEquals(mark, journey.recordAbove)
            assertEquals(false, journey.topIsRecord)
        }

        val sky = journey(150.0, days(400))
        assertEquals(listOf<Long>(30, 90, 180), sky.marks)
        assertEquals(180, sky.top)
        assertEquals(400L, sky.recordAbove)
    }

    @Test
    fun aBeatenRecordGivesTheNextMark() {
        val journey = journey(23.0, days(21))
        assertEquals(true, journey.newRecord)
        assertEquals(false, journey.topIsRecord)
        assertEquals(30, journey.top)
        assertEquals(null, journey.recordAbove)

        assertEquals(1095, journey(800.0, days(400)).top)
        // Longer by an hour is beaten already, equal is not.
        assertEquals(true, journey(21.5, Duration.ofDays(21) + Duration.ofHours(11)).newRecord)
        assertEquals(false, journey(21.0, days(21)).newRecord)
    }

    @Test
    fun spaceShowsAtMostFourPlanetsAboveItsBase() {
        assertEquals(listOf<Long>(365, 730, 1095, 1460, 1825), journey(1500.0, null).marks)
        assertEquals(listOf<Long>(1095, 1460, 1825, 2190, 2300), journey(2200.0, days(2300)).marks)
    }

    @Test
    fun theBaseOfSpaceIsNeverAboveTheReachedMark() {
        // After a relapse from a record of many years the planets in between are skipped.
        val journey = journey(200.0, days(2300))
        assertEquals(listOf<Long>(180, 1460, 1825, 2190, 2300), journey.marks)
        assertEquals(20.0 / (1460 - 180) / 4, journey.level, 1e-9)
        assertEquals(listOf<Long>(365, 1460, 1825, 2190, 2300), journey(400.0, days(2300)).marks)
    }

    @Test
    fun aRecordThatIsNotAMarkLooksLikeTheNextOne() {
        assertEquals(branchShape(30), branchShape(21))
        assertEquals(4, branchShape(21))
        assertEquals(cloudShape(180), cloudShape(120))
        assertEquals(0, cloudShape(120))
        assertEquals(Planet.OLIVE, planet(181))
        assertEquals(Planet.OLIVE, planet(364))
        assertEquals(Planet.MOON, planet(365))
        assertEquals(Planet.RINGED, planet(760))
    }

    @Test
    fun aMarkAlwaysLooksTheSame() {
        assertEquals(listOf(0, 1, 2, 3, 0), listOf<Long>(1, 3, 7, 14, 90).map(::branchShape))
        // The places of the clouds are 60, 46 and 70 dp: 90 is at the third, 180 at the first.
        assertEquals(listOf(2, 0), listOf<Long>(90, 180).map(::cloudShape))
        assertEquals(
            listOf(Planet.MOON, Planet.OLIVE, Planet.RINGED, Planet.CLAY, Planet.OLIVE),
            listOf<Long>(365, 730, 1095, 1460, 1825).map(::planet),
        )
    }
}
