package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.domain.addiction.Planet
import app.hibou.tracker.domain.addiction.Scene
import app.hibou.tracker.domain.addiction.cloudShape
import app.hibou.tracker.domain.addiction.journeyMarks
import kotlin.math.abs
import kotlin.math.hypot

// Where everything of the owl's journey is (design A8), in dp from the top left of the path.

internal const val PATH_WIDTH = 170f
internal const val PATH_HEIGHT = 286f

/** The left edge of the label of the top, right of the owl on the crown with its thing. */
internal const val TOP_LABEL_X = 72f

/** Room above the highest platform, more when a record peeks in there. */
internal fun topPad(journey: Journey): Float = if (journey.recordAbove != null) 66f else 40f

/** The height of a [level] from 0, the base of the scene, to 1, its top. */
internal fun levelY(level: Double, pad: Float): Float = pad + ((1 - level) * (PATH_HEIGHT - pad - 30)).toFloat()

/** The tag of the streak grows to the left for long numbers, its right end staying at the edge of the path. */
internal fun tagWidth(textWidth: Float): Float = maxOf(40f, textWidth + 12)

/** The middle of the tag of the streak: at the [level], or 4 below the [label] of the top if it would cover it. */
internal fun tagY(level: Float, label: Rect, width: Float): Float {
    // It is 24 high, has a stem of 8 at its left and keeps 4 from the side of the label.
    val covers = Rect(PATH_WIDTH - width - 12, level - 12, PATH_WIDTH, level + 12).overlaps(label)
    return if (covers) label.bottom + 4 + 12 else level
}

/**
 * Where the number of a mark with its [baseline] starts: at [x], right of its platform, which reaches [half]
 * to both sides of [centre]. If the tag at [tagY] is at its height, it ends 4 before the stem, which starts at
 * [stem] and has a round end of 1. If that puts it on the platform, it goes to the other side, where there is
 * room.
 */
internal fun markX(
    x: Float,
    width: Float,
    baseline: Float,
    tagY: Float,
    stem: Float,
    centre: Float,
    half: Float,
): Float {
    // The middle of the digits is about 5 above the baseline.
    if (abs(tagY - (baseline - 5)) >= 20) return x
    val shifted = minOf(x, stem - 5 - width)
    val otherSide = centre - half - 4 - width
    return if (shifted < centre + half + 1 && otherSide >= 0) otherSide else shifted
}

/** How far a planet of radius [r] reaches to both sides of its middle, with its ring. */
internal fun planetHalf(kind: Planet, r: Float): Float = if (kind == Planet.RINGED) r * 1.7f else r

/** The middle of the cloud of a mark. */
internal fun cloudX(days: Long): Float = floatArrayOf(60f, 46f, 70f)[cloudShape(days)]

/** The middle of the planet of a mark, round the list of all marks like the clouds. */
internal fun planetX(days: Long): Float = floatArrayOf(66f, 50f, 76f, 58f)[journeyMarks(days - 1).size % 4]

/** The left edge of the owl's body and the bottom of its feet on platform [i] of the tree, [top] being the crown. */
internal fun treeSeat(i: Int, top: Int, pad: Float): Offset = when (i) {
    0 -> Offset(40f, 284f)
    top -> Offset(20f, 28f)
    else -> Offset(40f, levelY(i.toDouble() / top, pad) + 3)
}

/** The platform of the last mark reached, 0 being the base of the scene. */
internal fun reachedPlatform(journey: Journey): Int = journey.marks.indexOfLast { it <= (journey.reached ?: 0) }

/** The owl sits on the platform of the last mark reached. */
internal fun owlSeat(journey: Journey): Offset = platformSeat(journey, reachedPlatform(journey))

/** Where the owl sits on platform [i] of the scene. */
internal fun platformSeat(journey: Journey, i: Int): Offset {
    val marks = journey.marks
    val pad = topPad(journey)
    val y = levelY(i.toDouble() / marks.lastIndex, pad)
    return when {
        journey.scene == Scene.TREE -> treeSeat(i, marks.lastIndex, pad)
        // The low cloud of both scenes, or the edge of the planet that is the base of space.
        i == 0 -> Offset(38f, if (marks[0] <= 180) 264f else 262f)
        journey.scene == Scene.SKY -> Offset(cloudX(marks[i]) - 14, y - 2)
        else -> Offset(planetX(marks[i]) - 14, y + 2)
    }
}

/** The circles of leaves of the crown of the tree, the dark ones marked, in the order they are drawn. */
internal val CROWN = listOf(
    Tuft(4f, 36f, 20f, true), Tuft(8f, 26f, 22f), Tuft(14f, 4f, 18f),
    Tuft(34f, 22f, 14f), Tuft(28f, 40f, 12f, true), Tuft(24f, 34f, 11f),
)

/** The sky has the same crown, smaller and moved down. */
internal const val SKY_CROWN_SCALE = 0.9f
internal const val SKY_CROWN_TOP = 200f

/** Whether a dot of radius [r] in the sky touches the leaves of the crown. */
internal fun overSkyCrown(x: Float, y: Float, r: Float): Boolean = CROWN.any {
    hypot(x - it.dx * SKY_CROWN_SCALE, y - SKY_CROWN_TOP - it.dy * SKY_CROWN_SCALE) < it.r * SKY_CROWN_SCALE + r
}

/** A circle of leaves, from the tip of its branch. */
internal class Tuft(val dx: Float, val dy: Float, val r: Float, val dark: Boolean = false)

/** [kinkAt] is a share of the [length]; [rise] is how much higher the tip is than the start. */
internal class Branch(
    val length: Float,
    val rise: Float,
    val kinkAt: Float,
    val bend: Float,
    val width: Float,
    val tuft: List<Tuft>,
)

/** In the order of [app.hibou.tracker.domain.addiction.branchShape]. */
internal val BRANCHES = listOf(
    Branch(60f, 4f, 0.5f, -3f, 7f, listOf(Tuft(-2f, 3f, 7f, true), Tuft(6f, -2f, 9f), Tuft(14f, 3f, 6f))),
    Branch(70f, 9f, 0.6f, 3f, 6f, listOf(Tuft(0f, 0f, 8f), Tuft(9f, 4f, 6f, true), Tuft(4f, -8f, 6f))),
    Branch(
        56f, 2f, 0.45f, -5f, 7f,
        listOf(Tuft(-3f, 2f, 6f, true), Tuft(5f, -3f, 8f), Tuft(13f, -6f, 5f), Tuft(12f, 4f, 5f, true)),
    ),
    Branch(66f, 12f, 0.55f, 0f, 6f, listOf(Tuft(0f, 1f, 9f), Tuft(10f, -4f, 6f), Tuft(-6f, -5f, 5f, true))),
    Branch(
        62f, 6f, 0.4f, 4f, 7f,
        listOf(Tuft(-1f, 4f, 6f, true), Tuft(7f, -1f, 8f), Tuft(15f, 2f, 6f, true), Tuft(6f, -9f, 5f)),
    ),
)
