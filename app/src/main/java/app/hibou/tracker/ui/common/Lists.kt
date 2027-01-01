package app.hibou.tracker.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

/** The shape of a row in a group: round at the ends of the group, nearly square between rows. */
internal fun groupShape(first: Boolean, last: Boolean): RoundedCornerShape {
    val top = if (first) 26.dp else 10.dp
    val bottom = if (last) 26.dp else 10.dp
    return RoundedCornerShape(topStart = top, topEnd = 10.dp, bottomEnd = bottom, bottomStart = 10.dp)
}

/**
 * Fades the last 24 dp of a list into the background, so that it is not cut by a straight line
 * above a button. Goes before the scroll modifier, and the content needs as much padding at its end.
 */
@Composable
internal fun Modifier.bottomFade(): Modifier {
    val background = MaterialTheme.colorScheme.background
    return drawWithContent {
        drawContent()
        val height = 24.dp.toPx()
        val top = size.height - height
        drawRect(
            Brush.verticalGradient(listOf(background.copy(alpha = 0f), background), startY = top, endY = size.height),
            topLeft = Offset(0f, top),
            size = Size(size.width, height),
        )
    }
}
