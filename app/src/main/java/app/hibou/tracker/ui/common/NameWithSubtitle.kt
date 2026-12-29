package app.hibou.tracker.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/** A name with a smaller, dimmer one under it, if there is one. */
@Composable
internal fun NameWithSubtitle(
    name: AnnotatedString,
    subtitle: AnnotatedString?,
    modifier: Modifier = Modifier,
    nameModifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
) {
    Column(modifier) {
        Text(name, nameModifier, style = style, fontWeight = fontWeight)
        if (subtitle != null) {
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
