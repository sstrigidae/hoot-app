package app.hibou.tracker.domain.addiction

import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneySweepTest {
    private val records = listOf(null, 0.5, 1.0, 20.0, 30.0, 30.5, 50.0, 100.0, 180.5, 250.0, 365.0, 800.0, 2000.0)

    @Test
    fun everyStreakAndRecordGiveADrawableJourney() {
        for (recordDays in records) {
            val record = recordDays?.let { Duration.ofHours((it * 24).toLong()) }
            var before: Journey? = null
            for (step in 0..4800) {
                val streak = step / 4.0
                val journey = journey(streak, record)
                check(journey, streak, recordDays, "streak $streak, record $recordDays")
                before?.let {
                    val at = "streak $streak, record $recordDays"
                    assertTrue(at, (journey.reached ?: 0) >= (it.reached ?: 0))
                    assertTrue(at, journey.scene >= it.scene)
                    // On the same platforms the owl never goes down.
                    if (journey.marks == it.marks) assertTrue(at, journey.level >= it.level)
                }
                before = journey
            }
        }
    }

    private fun check(journey: Journey, streak: Double, record: Double?, at: String) {
        val scene = if (streak < 30) Scene.TREE else if (streak < 180) Scene.SKY else Scene.SPACE
        assertEquals(at, scene, journey.scene)

        val marks = journey.marks
        assertTrue(at, marks.size >= 2)
        assertTrue(at, marks.zipWithNext().all { (low, high) -> low < high })
        assertEquals(at, marks.last(), journey.top)
        assertTrue(at, journey.level in 0.0..1.0)

        val all = journeyMarks(3000)
        assertEquals(at, all.lastOrNull { it <= streak }, journey.reached)
        journey.reached?.let { assertTrue(at, it in marks) }
        when (scene) {
            Scene.TREE -> assertEquals(at, 0L, marks.first())
            Scene.SKY -> assertEquals(at, 30L, marks.first())
            Scene.SPACE -> {
                assertTrue(at, marks.first() >= 180 && marks.first() <= journey.reached!!)
                assertTrue(at, marks.size <= 5)
            }
        }
        // Between the base and the top no mark is left out, except right above the base of space.
        val between = marks.drop(1).dropLast(1)
        val expected = all.filter { it > marks.first() && it < journey.top }
        assertEquals(at, if (scene == Scene.SPACE) expected.takeLast(between.size) else expected, between)
        if (scene == Scene.SPACE && between.size < expected.size) assertEquals(at, 5, marks.size)

        // The level is that of the place between its two platforms, all steps being equally high.
        val low = marks.indexOfLast { it <= streak }
        val level = if (low == marks.lastIndex) {
            1.0
        } else {
            (low + (streak - marks[low]) / (marks[low + 1] - marks[low])) / marks.lastIndex
        }
        assertEquals(at, level, journey.level, 1e-9)

        assertEquals(at, record != null && streak > record, journey.newRecord)
        assertTrue(at, !(journey.topIsRecord && journey.newRecord))
        // The shown days are whole, so the top is never under them.
        assertTrue(at, journey.top >= streak.toLong())
        if (record == null || journey.newRecord) {
            assertEquals(at, all.first { it > streak }, journey.top)
            assertTrue(at, !journey.topIsRecord)
        }

        val sceneTop = when (scene) {
            Scene.TREE -> 30.0
            Scene.SKY -> 180.0
            Scene.SPACE -> null
        }
        if (record != null && sceneTop != null && record > sceneTop) {
            assertEquals(at, record.toLong(), journey.recordAbove)
            assertEquals(at, sceneTop.toLong(), journey.top)
            assertTrue(at, !journey.topIsRecord)
        } else {
            assertNull(at, journey.recordAbove)
            if (record != null && !journey.newRecord) {
                val days = record.toLong()
                if (days > marks.first()) {
                    assertEquals(at, days, journey.top)
                    assertTrue(at, journey.topIsRecord)
                } else {
                    assertEquals(at, all.first { it > marks.first() }, journey.top)
                    assertEquals(at, journey.top == days, journey.topIsRecord)
                }
            }
        }
    }

    @Test
    fun aMarkLooksTheSameAtEveryStreakAndNeighboursDiffer() {
        for (streak in 0..1200) {
            for (recordDays in records) {
                val journey = journey(streak.toDouble(), recordDays?.let { Duration.ofHours((it * 24).toLong()) })
                val marks = journey.marks.drop(1)
                val shapes = when (journey.scene) {
                    Scene.TREE -> marks.map(::branchShape)
                    Scene.SKY -> marks.map(::cloudShape)
                    Scene.SPACE -> marks.map { planet(it).ordinal }
                }
                assertTrue(
                    "streak $streak, record $recordDays: $marks",
                    shapes.zipWithNext().all { (low, high) -> low != high },
                )
            }
        }
    }
}
