package app.hibou.tracker.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val HANDLE_WIDTH = 120.dp

/** The panel from the bottom that the whole app uses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    containerColor: Color,
    /** Stays under the content, which scrolls. */
    footer: @Composable ColumnScope.() -> Unit = {},
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val pull = remember(scroll) { PullFromTop() }
    SoftSheetMotion { inside ->
        ModalBottomSheet(
            onDismissRequest,
            sheetState = sheetState,
            containerColor = containerColor,
            dragHandle = { HandleRow(Modifier.pullsFromTop(scroll, pull).scrolls(scroll)) },
            // The bottom inset is part of the body below, so that a drag there scrolls too.
            contentWindowInsets = { BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Top) },
        ) {
            val bottom = BottomSheetDefaults.windowInsets.only(WindowInsetsSides.Bottom)
            inside {
                Column {
                    val pulls = Modifier.fillMaxWidth().pullsFromTop(scroll, pull)
                    Column(Modifier.weight(1f, fill = false).then(pulls).verticalScroll(scroll), content = content)
                    // Beside the content and not around it: of two nested scrollables with one state, a touch
                    // during a glide starts both, and they stop each other for the rest of the drag.
                    Column(pulls.scrolls(scroll).windowInsetsPadding(bottom), content = footer)
                }
            }
        }
    }
}

/** The handle pulls the panel; the empty space beside it scrolls like the rest of the body. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HandleRow(modifier: Modifier) {
    Box(Modifier.fillMaxWidth()) {
        // A tap here must not reach the handle's own click, which closes the panel.
        Spacer(Modifier.matchParentSize().then(modifier).pointerInput(Unit) { detectTapGestures {} })
        // The empty pointer input keeps the touches on the handle away from the space behind it.
        Box(Modifier.align(Alignment.Center).width(HANDLE_WIDTH).pointerInput(Unit) {}, Alignment.Center) {
            BottomSheetDefaults.DragHandle()
        }
    }
}

/** Scrolls the panel's content by a drag outside of it. */
private fun Modifier.scrolls(state: ScrollState) = scrollable(state, Orientation.Vertical, reverseDirection = true)

/** The rule of [pullsFromTop] for a panel that is not an [AppSheet]. */
@Composable
internal fun Modifier.pullsFromTop(state: ScrollState): Modifier =
    pullsFromTop(state, remember(state) { PullFromTop() })

/**
 * A swipe down pulls the panel away only if it began with the content already at its top; one that scrolls back
 * to the top stops there.
 */
private fun Modifier.pullsFromTop(state: ScrollState, pull: PullFromTop) =
    nestedScroll(pull)
        .pointerInput(state) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pull.allowed = !state.canScrollBackward
            }
        }

/**
 * Keeps what the content did not scroll down away from the panel, unless [allowed]. A swipe past the end of the
 * content would make the panel hop, so it stops here too.
 */
private class PullFromTop : NestedScrollConnection {
    var allowed = true

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (!allowed && available.y > 0) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (!allowed || available.y < 0) Velocity(0f, available.y) else Velocity.Zero
}

/**
 * Closes a panel by one of its buttons: it slides away and then [then] runs, which takes it off
 * the screen. It runs even if the sliding is cut short, and only once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun rememberSheetClose(sheet: SheetState): (then: () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    return { then ->
        if (!closing) {
            closing = true
            scope.launch { sheet.hide() }.invokeOnCompletion { then() }
        }
    }
}
