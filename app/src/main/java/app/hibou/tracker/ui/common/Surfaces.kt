package app.hibou.tracker.ui.common

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hibou.tracker.ui.theme.LocalExtraColors

/** A strip along the bottom inside [shape], like the edge of a wooden shelf. */
@Composable
internal fun Modifier.shelf(shape: Shape, height: Dp = 3.dp, color: Color = LocalExtraColors.current.line): Modifier =
    drawWithCache {
        val whole = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val raised = Path().apply { addPath(whole, Offset(0f, -height.toPx())) }
        val strip = Path.combine(PathOperation.Difference, whole, raised)
        onDrawWithContent {
            drawContent()
            drawPath(strip, color)
        }
    }

private val SeamShape = RoundedCornerShape(topStart = 26.dp, topEnd = 9.dp, bottomEnd = 26.dp, bottomStart = 9.dp)

/** A dashed stitch just inside a card, under what is on it. */
@Composable
internal fun Modifier.seam(): Modifier {
    val color = if (isSystemInDarkTheme()) Color(0x1FFFFFFF) else LocalExtraColors.current.line
    return drawWithCache {
        // 7 dp from the edge to the outer side of the line.
        val inset = 7.75.dp.toPx()
        val inner = Size(size.width - 2 * inset, size.height - 2 * inset)
        val path = Path().apply {
            addOutline(SeamShape.createOutline(inner, layoutDirection, this@drawWithCache))
            translate(Offset(inset, inset))
        }
        val dash = 4.dp.toPx()
        val stroke = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
        onDrawBehind { drawPath(path, color, style = stroke) }
    }
}
