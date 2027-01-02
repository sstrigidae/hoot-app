package app.hibou.tracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R

/** The top bar of a screen with a way back. As tall as a TopAppBar, but grows with a long title. */
@Composable
internal fun BackBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    onClose: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            // A screen reader is told of the new screen and moves to it.
            .semantics { if (title.isNotEmpty()) paneTitle = title },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
        }
        // The actions go under the title when a large font leaves no room for its words.
        FlowRow(Modifier.weight(1f), itemVerticalAlignment = Alignment.CenterVertically) {
            NameWithSubtitle(
                AnnotatedString(title),
                subtitle?.let(::AnnotatedString),
                Modifier.weight(1f).widthIn(min = 170.dp).padding(start = 4.dp),
                nameModifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        // Outside the actions, so that it stays in the corner when they go under the title.
        if (onClose != null) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
            }
        }
    }
}

@Composable
internal fun BackBar(@StringRes title: Int, onBack: () -> Unit) = BackBar(stringResource(title), onBack)
