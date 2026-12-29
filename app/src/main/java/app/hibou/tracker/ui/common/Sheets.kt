package app.hibou.tracker.ui.common

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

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
