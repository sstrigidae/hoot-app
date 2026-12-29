package app.hibou.tracker.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em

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
    // In a row taller than the text the text is in the middle.
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(name, nameModifier, style = style.tight(), fontWeight = fontWeight)
        if (subtitle != null) {
            Text(
                subtitle,
                // Wider than the space between the lines of one name, so the two read as two blocks.
                Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tight(),
            )
        }
    }
}

/** Wrapped lines close together. The trim keeps the full ascent and descent at the ends, so nothing is cut. */
private fun TextStyle.tight() = copy(
    lineHeight = 1.15.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Proportional, LineHeightStyle.Trim.Both),
)
