package app.hibou.tracker.ui.common

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.ui.theme.LocalExtraColors

private val FieldShape = RoundedCornerShape(26.dp)
private val SegmentShape = RoundedCornerShape(22.dp)

/** One choice of a few, side by side in a field; the chosen one is filled and ticked. */
@Composable
internal fun <T> Segments(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: @Composable (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The field grows with its tallest label, so a large font is not clipped.
            .height(IntrinsicSize.Min)
            .alpha(if (enabled) 1f else 0.38f)
            .background(LocalExtraColors.current.surface2, FieldShape)
            .padding(horizontal = 4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            val source = remember { MutableInteractionSource() }
            // The touch target takes the whole height of the field, around the 44 dp that are seen.
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .squish(rememberPress(source), x = 0.94f, y = 0.92f)
                    .selectable(
                        selected = on,
                        interactionSource = source,
                        indication = null,
                        enabled = enabled,
                        role = Role.RadioButton,
                    ) { onSelect(option) }
                    .padding(vertical = 4.dp),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .heightIn(min = 44.dp)
                        .clip(SegmentShape)
                        .background(if (on) colors.primary else Color.Transparent)
                        .indication(source, LocalIndication.current)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (on) colors.onPrimary else colors.onSurfaceVariant,
                    ) {
                        if (on) {
                            Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp))
                        }
                        Box(Modifier.weight(1f, fill = false)) {
                            ProvideTextStyle(MaterialTheme.typography.labelLarge) { label(option) }
                        }
                    }
                }
            }
        }
    }
}
