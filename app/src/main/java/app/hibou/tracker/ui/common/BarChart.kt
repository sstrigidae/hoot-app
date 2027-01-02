package app.hibou.tracker.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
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

/** [text] is [value] as written above the bar, [label] is written below it. An [outlined] bar is only tinted. */
data class ChartBar(val value: Float, val text: String, val label: String, val outlined: Boolean)

/** Labelled bars from zero with trends over them, the newest at the right edge. A long row scrolls sideways. */
@Composable
fun BarChart(
    bars: List<ChartBar>,
    modifier: Modifier = Modifier,
    straight: List<Double>? = null,
    smoothed: List<Double>? = null,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val labelStyle = MaterialTheme.typography.bodySmall
    val valueStyle = labelStyle.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Every bar gets the width of the longest text, so large fonts do not overlap.
    val slot = remember(bars, valueStyle, density) {
        val widest = bars.maxOf {
            maxOf(measurer.measure(it.text, valueStyle).size.width, measurer.measure(it.label, labelStyle).size.width)
        }
        max(56.dp, with(density) { widest.toDp() } + 8.dp)
    }
    // The trends count too: bars written as 0,0 leave them no room of their own.
    val highest = maxOf(
        bars.maxOf { it.value },
        straight?.maxOrNull()?.toFloat() ?: 0f,
        smoothed?.maxOrNull()?.toFloat() ?: 0f,
    )

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = rememberLazyListState(initialFirstVisibleItemIndex = bars.lastIndex),
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.End,
    ) {
        items(bars.size) { index ->
            val bar = bars[index]
            Column(
                modifier = Modifier
                    .width(slot)
                    .clearAndSetSemantics { contentDescription = "${bar.label}, ${bar.text}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.width(slot).height(180.dp)) {
                    val text = measurer.measure(bar.text, valueStyle)
                    val gap = 4.dp.toPx()
                    val room = size.height - text.size.height - gap * 2
                    fun heightOf(value: Float) = if (highest == 0f) 0f else value / highest * room
                    val height = heightOf(bar.value)
                    val top = size.height - gap - height
                    if (height > 0f) {
                        val width = 28.dp.toPx()
                        val stroke = 2.dp.toPx()
                        // Half of the stroke lies outside the shape, so an outline is drawn smaller.
                        val inset = if (bar.outlined) stroke / 2 else 0f
                        val topLeft = Offset((size.width - width) / 2 + inset, top + inset)
                        val barSize = Size(width - inset * 2, (height - inset * 2).coerceAtLeast(0f))
                        val corner = CornerRadius(8.dp.toPx())
                        drawRoundRect(extra.bar, topLeft, barSize, corner, alpha = if (bar.outlined) 0.25f else 1f)
                        if (bar.outlined) drawRoundRect(extra.bar, topLeft, barSize, corner, style = Stroke(stroke))
                    }
                    val floor = size.height - gap
                    val at = { of: Int, value: Float -> Offset((of - index + 0.5f) * size.width, floor - heightOf(value)) }
                    straight?.let { drawTrend(it, colors.onSurface, dashed = true, floor, at = at) }
                    smoothed?.let { drawTrend(it, extra.smooth, dashed = false, floor, at = at) }
                    val textAt = Offset((size.width - text.size.width) / 2, top - gap - text.size.height)
                    // A trend would cross the value without a background of the card's colour.
                    drawRect(colors.surfaceContainer, textAt, text.size.toSize())
                    drawText(text, topLeft = textAt)
                }
                Text(bar.label, color = colors.onSurfaceVariant, style = labelStyle)
            }
        }
    }
}
