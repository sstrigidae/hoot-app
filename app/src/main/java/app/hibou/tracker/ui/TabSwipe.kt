package app.hibou.tracker.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private val SWIPE_DISTANCE = 96.dp

/**
 * A long sideways swipe over the root screen of [tab] leads to the neighbouring tab. Whatever is
 * inside gets the gesture first, and the edges are left to the system's "Back".
 */
@Composable
internal fun Modifier.tabSwipe(tab: Tab, onSelect: (Tab) -> Unit): Modifier {
    val insets = WindowInsets.systemGestures
    val direction = LocalLayoutDirection.current
    val onTab by rememberUpdatedState(onSelect)
    return pointerInput(tab, insets, direction) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val left = insets.getLeft(this, direction)
            val right = size.width - insets.getRight(this, direction)
            if (down.position.x < left || down.position.x > right) return@awaitEachGesture
            var swiping = false
            while (true) {
                val change = awaitPointerEvent().changes.find { it.id == down.id } ?: break
                if (change.isConsumed) break
                val moved = change.position - down.position
                if (!swiping) {
                    val slop = viewConfiguration.touchSlop
                    if (abs(moved.y) > slop && !isSideways(moved)) break
                    swiping = abs(moved.x) > slop && isSideways(moved)
                }
                // Consumed, so that a button under the finger is not clicked.
                if (swiping) change.consume()
                if (!change.pressed) {
                    if (swiping) swipedTab(tab, moved, SWIPE_DISTANCE.toPx())?.let(onTab)
                    break
                }
            }
        }
    }
}

/** Twice as far to the side as up or down. */
private fun isSideways(moved: Offset) = abs(moved.x) > 2 * abs(moved.y)

/** The tab that a swipe by [moved] from [from] leads to; a swipe to the left goes to the tab on the right. */
internal fun swipedTab(from: Tab, moved: Offset, minDistance: Float): Tab? {
    if (abs(moved.x) < minDistance || !isSideways(moved)) return null
    return Tab.entries.getOrNull(from.ordinal + if (moved.x < 0) 1 else -1)
}
