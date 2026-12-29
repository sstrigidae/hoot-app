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
import app.hibou.tracker.ui.theme.LocalExtraColors

/** [text] is [value] as written above the bar, [label] is written below it. An [outlined] bar is only tinted. */
data class ChartBar(val value: Float, val text: String, val label: String, val outlined: Boolean)

/** Labelled bars from zero, the newest at the right edge. A long row scrolls sideways. */
@Composable
fun BarChart(bars: List<ChartBar>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val fill = LocalExtraColors.current.progress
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
    val highest = bars.maxOf { it.value }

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
                    val height = if (highest == 0f) 0f else bar.value / highest * room
                    val top = size.height - gap - height
                    if (height > 0f) {
                        val width = 28.dp.toPx()
                        val stroke = 2.dp.toPx()
                        // Half of the stroke lies outside the shape, so an outline is drawn smaller.
                        val inset = if (bar.outlined) stroke / 2 else 0f
                        val topLeft = Offset((size.width - width) / 2 + inset, top + inset)
                        val barSize = Size(width - inset * 2, (height - inset * 2).coerceAtLeast(0f))
                        val corner = CornerRadius(8.dp.toPx())
                        drawRoundRect(fill, topLeft, barSize, corner, alpha = if (bar.outlined) 0.25f else 1f)
                        if (bar.outlined) drawRoundRect(fill, topLeft, barSize, corner, style = Stroke(stroke))
                    }
                    drawText(text, topLeft = Offset((size.width - text.size.width) / 2, top - gap - text.size.height))
                }
                Text(bar.label, color = colors.onSurfaceVariant, style = labelStyle)
            }
        }
    }
}
