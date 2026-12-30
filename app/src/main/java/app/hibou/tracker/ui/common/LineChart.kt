package app.hibou.tracker.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.toSize
import app.hibou.tracker.ui.theme.LocalExtraColors

/** [text] is [value] as written above the point, [label] is written below it. */
data class ChartPoint(val value: Float, val text: String, val label: String)

/** A line through labelled points with a trend over it. A long one scrolls sideways and starts at its newest end. */
@Composable
fun LineChart(points: List<ChartPoint>, modifier: Modifier = Modifier, straight: List<Double>? = null) {
    val colors = MaterialTheme.colorScheme
    val line = LocalExtraColors.current.progress
    val labelStyle = MaterialTheme.typography.bodySmall
    val valueStyle = labelStyle.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Every point gets the width of the longest text, so large fonts do not overlap.
    val slot = remember(points, valueStyle, density) {
        val widest = points.maxOf {
            maxOf(measurer.measure(it.text, valueStyle).size.width, measurer.measure(it.label, labelStyle).size.width)
        }
        max(56.dp, with(density) { widest.toDp() } + 8.dp)
    }
    val lowest = points.minOf { it.value }
    val range = points.maxOf { it.value } - lowest
    // Equal values lie in the middle.
    fun height(value: Float) = if (range == 0f) 0.5f else (value - lowest) / range

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = rememberLazyListState(initialFirstVisibleItemIndex = points.lastIndex),
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        items(points.size) { index ->
            val point = points[index]
            Column(
                modifier = Modifier
                    .width(slot)
                    .clearAndSetSemantics { contentDescription = "${point.label}, ${point.text}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.width(slot).height(180.dp)) {
                    val text = measurer.measure(point.text, valueStyle)
                    val dot = 5.dp.toPx()
                    val gap = 4.dp.toPx()
                    val top = text.size.height + gap + dot
                    fun y(value: Float) = top + (1 - height(value)) * (size.height - top - dot)
                    val center = Offset(size.width / 2, y(point.value))
                    // Half of the way to each neighbour; the neighbour draws the other half.
                    listOf(index - 1 to 0f, index + 1 to size.width).forEach { (other, edge) ->
                        if (other in points.indices) {
                            val middle = Offset(edge, (center.y + y(points[other].value)) / 2)
                            drawLine(line, center, middle, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                    drawCircle(line, dot, center)
                    straight?.let {
                        val floor = if (range == 0f) size.height else y(0f)
                        drawTrend(it, colors.onSurface, dashed = true, floor) { of, value ->
                            Offset((of - index + 0.5f) * size.width, y(value))
                        }
                    }
                    val textAt = Offset(center.x - text.size.width / 2, center.y - top)
                    // A steep line would cross the value without a background of the card's colour.
                    drawRect(colors.surfaceContainer, textAt, text.size.toSize())
                    drawText(text, topLeft = textAt)
                }
                Text(point.label, color = colors.onSurfaceVariant, style = labelStyle)
            }
        }
    }
}
