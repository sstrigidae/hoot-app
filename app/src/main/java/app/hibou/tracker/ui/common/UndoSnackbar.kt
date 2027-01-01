package app.hibou.tracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R

internal val SnackbarShape = RoundedCornerShape(20.dp)

/** A snackbar rises into place and leaves the same way. */
@Composable
internal fun SnackbarMotion(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible,
        modifier,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
    ) {
        content()
    }
}

/** The message with "Undo". The caller decides how long it stays. */
@Composable
fun UndoSnackbar(@StringRes message: Int, onUndo: () -> Unit, modifier: Modifier = Modifier) =
    UndoSnackbar(stringResource(message), onUndo, modifier)

@Composable
fun UndoSnackbar(message: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Snackbar(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .heightIn(min = 52.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        action = {
            TextButton(
                onClick = onUndo,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryContainer),
            ) {
                Text(stringResource(R.string.undo))
            }
        },
        shape = SnackbarShape,
        containerColor = colors.onSurface,
        contentColor = colors.surfaceContainer,
    ) {
        Text(message)
    }
}
