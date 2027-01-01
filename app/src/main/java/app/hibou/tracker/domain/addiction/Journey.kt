package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant

// The owl's journey, which shows the streak of an addiction (spec 12.8).

private val FIRST_MARKS = listOf(1L, 3, 7, 14, 30, 90, 180, 365)
private const val YEAR = 365L
private const val TREE_TOP = 30L
private const val SKY_TOP = 180L
private const val MAX_PLANETS = 4

/** 1, 3, 7, 14, 30, 90, 180, 365 and then every full year, up to [upTo] days. */
fun journeyMarks(upTo: Long): List<Long> =
    FIRST_MARKS.filter { it <= upTo } + generateSequence(2 * YEAR) { it + YEAR }.takeWhile { it <= upTo }

enum class Scene { TREE, SKY, SPACE }

data class Journey(
    val scene: Scene,
    /**
     * The days of the platforms of the scene: its base (0 in the tree), the marks under the top, the top.
     * At least two, all different. Space has at most 4 above the base and may skip some right above it.
     */
    val marks: List<Long>,
    /** The last mark reached, null before the first one. */
    val reached: Long?,
    /** 0 at the base, 1 at the top, every step between platforms being equally high. */
    val level: Double,
    /**
     * The next mark if there is no record or it is beaten, the last one of the scene if the record is later.
     * Else the record, or the first mark above the base if the record is not above the base.
     */
    val top: Long,
    /** Whether [top] is the record, so that it is labelled as one. */
    val topIsRecord: Boolean,
    val newRecord: Boolean,
    /** The record if it belongs to a later scene. */
    val recordAbove: Long?,
)

/** [record] is the longest finished period, null before the first relapse. */
fun journey(streakDays: Double, record: Duration?): Journey {
    val scene = when {
        streakDays < TREE_TOP -> Scene.TREE
        streakDays < SKY_TOP -> Scene.SKY
        else -> Scene.SPACE
    }
    val (base, firstMark, sceneTop) = when (scene) {
        Scene.TREE -> Triple(0L, 1L, TREE_TOP)
        Scene.SKY -> Triple(TREE_TOP, 90L, SKY_TOP)
        Scene.SPACE -> Triple(SKY_TOP, YEAR, Long.MAX_VALUE)
    }
    val recordDays = record?.let { it.toMillis() / Duration.ofDays(1).toMillis().toDouble() }
    val newRecord = recordDays != null && streakDays > recordDays
    // By the exact time, so 30 and a half days belong to the sky.
    val recordLater = recordDays != null && recordDays > sceneTop
    val top = when {
        record == null || newRecord -> journeyMarks(streakDays.toLong() + YEAR).first { it > streakDays }
        recordLater -> sceneTop
        record.toDays() > base -> record.toDays()
        else -> firstMark
    }
    val reached = journeyMarks(streakDays.toLong()).lastOrNull()
    var marks = listOf(base) + journeyMarks(top - 1).filter { it > base } + top
    // Only space can have more: the mark under the last planets becomes its base, or the last reached one.
    if (scene == Scene.SPACE && marks.size > MAX_PLANETS + 1) {
        val under = marks[marks.lastIndex - MAX_PLANETS]
        marks = listOf(minOf(under, checkNotNull(reached))) + marks.takeLast(MAX_PLANETS)
    }
    return Journey(
        scene = scene,
        marks = marks,
        reached = reached,
        level = level(streakDays, marks),
        top = top,
        topIsRecord = !newRecord && !recordLater && top == record?.toDays(),
        newRecord = newRecord,
        recordAbove = record?.toDays()?.takeIf { recordLater },
    )
}

private fun level(days: Double, marks: List<Long>): Double {
    if (days <= marks.first()) return 0.0
    val next = marks.indexOfFirst { days <= it }
    if (next < 0) return 1.0
    val from = marks[next - 1]
    return (next - 1 + (days - from) / (marks[next] - from)) / marks.lastIndex
}

// The look of a platform depends only on its days, so it never changes. A record that is not a mark looks
// like the mark after it, so neighbours differ.

/** One of the 5 branches of the tree. */
fun branchShape(days: Long): Int = journeyMarks(days - 1).size % 5

/** One of the 3 places of a cloud. */
fun cloudShape(days: Long): Int = journeyMarks(days - 1).size % 3

enum class Planet { MOON, RINGED, CLAY, OLIVE }

/** A planet of space, [days] above its base. */
fun planet(days: Long): Planet {
    // Only 365 itself is the Moon, a record under it looks like the planet of 730.
    val year = if (days < YEAR) 2 else (days + YEAR - 1) / YEAR
    return if (year == 1L) Planet.MOON else listOf(Planet.RINGED, Planet.CLAY, Planet.OLIVE)[(year % 3).toInt()]
}

/** The animations of reaching a mark (design A9.2). */
enum class Animation { BRANCH, TAKE_OFF, CLOUD, TO_SPACE, MOON, PLANET }

/** What has been shown of a journey: the period, by its start in epoch seconds, and its last mark, 0 if none. */
data class Shown(val periodStart: Long, val mark: Long)

/**
 * What to play for the [reached] mark of the period from [periodStart], and what to remember. Nothing is
 * played if nothing is [stored] yet. Of several new marks only the last one is played.
 */
fun journeyToPlay(stored: Shown?, periodStart: Instant, reached: Long?): Pair<Animation?, Shown> {
    val now = Shown(periodStart.epochSecond, reached ?: 0)
    if (stored == null) return null to now
    val shownMark = if (stored.periodStart == now.periodStart) stored.mark else 0
    if (reached != null && reached > shownMark) return animationOf(reached) to now
    return null to if (stored.periodStart == now.periodStart) stored else now
}

private fun animationOf(mark: Long): Animation = when {
    mark < TREE_TOP -> Animation.BRANCH
    mark == TREE_TOP -> Animation.TAKE_OFF
    mark < SKY_TOP -> Animation.CLOUD
    mark == SKY_TOP -> Animation.TO_SPACE
    mark == YEAR -> Animation.MOON
    else -> Animation.PLANET
}
