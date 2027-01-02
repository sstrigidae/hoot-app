package app.hibou.tracker.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.TrendDirection
import app.hibou.tracker.domain.trendDirection

/**
 * A trend through [line], where [at] places a value of an index. What lies outside the canvas or under
 * [floor] is cut, so the slots of a scrolling chart can each draw the whole line and show their part.
 */
fun DrawScope.drawTrend(
    line: List<Double>,
    color: Color,
    dashed: Boolean,
    floor: Float = size.height,
    stroke: Dp = 2.dp,
    at: (index: Int, value: Float) -> Offset,
) {
    val points = line.mapIndexed { index, value -> at(index, value.toFloat()) }
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.zipWithNext().forEach { (from, to) ->
            quadraticTo(from.x, from.y, (from.x + to.x) / 2, (from.y + to.y) / 2)
        }
        lineTo(points.last().x, points.last().y)
    }
    val width = stroke.toPx()
    val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null
    clipRect(bottom = minOf(size.height, floor + width / 2)) {
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash))
    }
}

/** Says in words where the straight [line] goes. */
@Composable
fun TrendCaption(line: List<Double>?, @StringRes up: Int = R.string.trend_up, @StringRes down: Int = R.string.trend_down) {
    if (line == null) return
    val text = when (trendDirection(line)) {
        TrendDirection.UP -> up
        TrendDirection.DOWN -> down
        TrendDirection.FLAT -> R.string.trend_flat
    }
    Text(stringResource(text), Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp))
}
