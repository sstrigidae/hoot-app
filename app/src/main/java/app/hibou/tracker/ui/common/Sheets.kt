package app.hibou.tracker.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch

/** The panel from the bottom that the whole app uses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState,
    containerColor: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    SoftSheetMotion { inside ->
        ModalBottomSheet(onDismissRequest, sheetState = sheetState, containerColor = containerColor) {
            inside { content() }
        }
    }
}

/**
 * The scrolling of a panel. A swipe down pulls the panel away only if it began with the content already at
 * its top; one that scrolls back to the top stops there.
 */
@Composable
internal fun Modifier.sheetScroll(state: ScrollState): Modifier {
    val pull = remember(state) { PullFromTop() }
    return nestedScroll(pull)
        .pointerInput(state) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pull.allowed = !state.canScrollBackward
            }
        }
        .verticalScroll(state)
}

/** Keeps what the content did not scroll down away from the panel, unless [allowed]. */
private class PullFromTop : NestedScrollConnection {
    var allowed = true

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (!allowed && available.y > 0) Offset(0f, available.y) else Offset.Zero

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (!allowed && available.y > 0) Velocity(0f, available.y) else Velocity.Zero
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
