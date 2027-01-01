package app.hibou.tracker.ui.addiction.journey

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.domain.addiction.Scene
import app.hibou.tracker.domain.addiction.journeyMarks

// Where everything of the owl's journey is (design A8), in dp from the top left of the path.

internal const val PATH_WIDTH = 170f
internal const val PATH_HEIGHT = 286f

/** The left edge of the label of the top, right of the owl on the crown with its thing. */
internal const val TOP_LABEL_X = 72f

/** Room above the highest platform, more when a record peeks in there. */
internal fun topPad(journey: Journey): Float = if (journey.recordAbove != null) 66f else 40f

/** The height of a [level] from 0, the base of the scene, to 1, its top. */
internal fun levelY(level: Double, pad: Float): Float = pad + ((1 - level) * (PATH_HEIGHT - pad - 30)).toFloat()

/** The middle of the tag of the streak: at the [level], or 4 below the [label] of the top if it would cover it. */
internal fun tagY(level: Float, label: Rect): Float {
    // The tag is 24 high, from the end of its stem at 122 to 170, and keeps 4 from the side of the label.
    val covers = Rect(118f, level - 12, 170f, level + 12).overlaps(label)
    return if (covers) label.bottom + 4 + 12 else level
}

/** The left edge of the owl's body and the bottom of its feet on platform [i] of the tree, [top] being the crown. */
internal fun treeSeat(i: Int, top: Int, pad: Float): Offset = when (i) {
    0 -> Offset(40f, 284f)
    top -> Offset(20f, 28f)
    else -> Offset(40f, levelY(i.toDouble() / top, pad) + 3)
}

/** The owl sits on the platform of the last mark reached. */
internal fun owlSeat(tree: Journey): Offset =
    treeSeat(tree.marks.indexOfLast { it <= (tree.reached ?: 0) }, tree.marks.lastIndex, topPad(tree))

/** Until sky and space are drawn, they show the whole tree with the owl on its crown. */
internal fun asTree(journey: Journey): Journey =
    if (journey.scene == Scene.TREE) {
        journey
    } else {
        journey.copy(
            scene = Scene.TREE,
            marks = listOf(0L) + journeyMarks(30),
            level = 1.0,
            top = 30,
            topIsRecord = false,
            newRecord = false,
            recordAbove = null,
        )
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
