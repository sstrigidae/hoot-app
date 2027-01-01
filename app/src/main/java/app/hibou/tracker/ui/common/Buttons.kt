package app.hibou.tracker.ui.common

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.ui.theme.LocalExtraColors

/** The one look of the buttons that act on a whole screen; a [secondary] one is quieter. */
@Composable
internal fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    secondary: Boolean = false,
    minHeight: Dp = if (secondary) 52.dp else 64.dp,
    shadow: Dp = 0.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val press = rememberPress(source)
    val corner = if (secondary) 26.dp else 32.dp
    val pressedCorner = corner - 6.dp
    // Read while drawing, so the strip follows the corners that the squish cuts.
    val cut = object : CornerSize {
        override fun toPx(shapeSize: Size, density: Density) =
            with(density) { squishCorner(corner, pressedCorner, press.value).toPx() }
    }
    val inner = if (secondary) Modifier else Modifier.shelf(RoundedCornerShape(cut), color = Color(0x22000000))
    Button(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = minHeight)
            .squish(press, x = 0.975f, y = 0.945f, corner = corner, pressedCorner = pressedCorner, shadow = shadow)
            .then(inner),
        enabled = enabled,
        // The corners at rest are cut by the squish above.
        shape = RoundedCornerShape(pressedCorner),
        colors = if (secondary) {
            ButtonDefaults.buttonColors(
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
        elevation = null,
        interactionSource = source,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp)) { content() }
    }
}

/**
 * A text button in the link colour; a [muted] one is for what should not draw the eye.
 */
@Composable
internal fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    muted: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (muted) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                LocalExtraColors.current.link
            },
        ),
        content = content,
    )
}
