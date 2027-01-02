package app.hibou.tracker.ui.common

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R
import app.hibou.tracker.domain.ChartRange
import app.hibou.tracker.domain.ChartView
import app.hibou.tracker.domain.Slot
import app.hibou.tracker.domain.TrendDirection
import app.hibou.tracker.domain.chartView
import app.hibou.tracker.domain.percentChange
import app.hibou.tracker.domain.trendPercent
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.FieldPosition
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.flow.drop

private const val SHOWN_DECIMALS = 2
private const val GRID_LINES = 3
private val PLOT_HEIGHT = 190.dp
private val DOT_RADIUS = 5.dp
// The share of the visible range left free under and over a joined line.
private const val LINE_MARGIN = 0.1

/** [value] as it is written, so bars with the same text are equally high. */
internal fun shownValue(value: Double, decimals: Int = SHOWN_DECIMALS): Double =
    BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_EVEN).toDouble()

/**
 * The top of the tip of a value at [valueY], [gap] above it. Without room there, a tip over a bar stays at the
 * top of the plot, but one of a line goes [below] its dot, not to hide it.
 */
internal fun tipTop(valueY: Float, height: Float, gap: Float, below: Boolean): Float {
    val above = valueY - height - gap
    return when {
        above >= 0 -> above
        below -> valueY + gap
        else -> 0f
    }
}

/** The distance between the grid lines of a chart that reaches [highest]: a round number, at least 1. */
internal fun gridStep(highest: Double): Double {
    val least = maxOf(1.0, highest / GRID_LINES)
    val scale = 10.0.pow(log10(least).toInt())
    return listOf(1, 2, 3, 4, 5, 6, 8, 10).first { it * scale >= ceil(least) }.times(scale)
}

/**
 * The bottom of the scale of a joined line and the distance between its grid lines, so that it shows the values
 * from [lowest] to [highest] with a small margin. The bottom is a multiple of that distance.
 */
internal fun lineScale(lowest: Double, highest: Double): Pair<Double, Double> {
    val margin = maxOf(1.0, (highest - lowest) * LINE_MARGIN)
    val least = maxOf(0.0, lowest - margin)
    var step = gridStep(highest + margin - least)
    fun bottom() = floor(least / step) * step
    // Rounding the bottom down may leave no room at the top; then the next round step is taken.
    while (bottom() + step * GRID_LINES < highest + margin) step = gridStep(step * GRID_LINES + 1)
    return bottom() to step
}

internal enum class AxisLabel { DAY, DAY_AND_MONTH, MONTH }

/** The date under the axis: each day of a week, each Monday of a month, each month of a year. */
internal fun axisLabel(date: LocalDate, range: ChartRange): AxisLabel? = when (range) {
    ChartRange.WEEK -> if (date.dayOfMonth == 1) AxisLabel.DAY_AND_MONTH else AxisLabel.DAY
    ChartRange.MONTH -> when {
        date.dayOfWeek != DayOfWeek.MONDAY -> null
        date.dayOfMonth <= 7 -> AxisLabel.DAY_AND_MONTH
        else -> AxisLabel.DAY
    }
    ChartRange.YEAR -> AxisLabel.MONTH
}

private fun formatter(skeleton: String, locale: Locale) =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

private fun period(from: LocalDate, to: LocalDate, skeleton: String, locale: Locale): String {
    val format = DateIntervalFormat.getInstance(skeleton, locale).apply { timeZone = TimeZone.GMT_ZONE }
    fun millis(date: LocalDate) = date.toEpochDay() * 86_400_000
    return format.format(DateInterval(millis(from), millis(to)), StringBuffer(), FieldPosition(0)).toString()
}

private fun numberFormat(decimals: Int, locale: Locale): NumberFormat =
    NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        maximumFractionDigits = decimals
    }

private fun numberText(value: Double, decimals: Int, locale: Locale): String =
    numberFormat(decimals, locale).format(value)

/** Writes a number with at most so many decimals, with one format for each count of them. */
@Composable
internal fun rememberNumberWriter(locale: Locale): (Double, Int) -> String = remember(locale) {
    val formats = HashMap<Int, NumberFormat>()
    val write = { value: Double, decimals: Int -> formats.getOrPut(decimals) { numberFormat(decimals, locale) }.format(value) }
    write
}

private fun percentText(percent: Int, locale: Locale): String =
    (if (percent > 0) "+" else "") + NumberFormat.getPercentInstance(locale).format(percent / 100.0)

/** The slot at the right edge; the newest is item 0. */
private fun LazyListState.rightEdge(lastIndex: Int): Int {
    val width = layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
    val passed = if (firstVisibleItemScrollOffset * 2 > width) 1 else 0
    return (lastIndex - firstVisibleItemIndex - passed).coerceAtLeast(0)
}

/**
 * Values over time with a switch between a week, a month and a year, scrolled by the day or the month, with
 * trends and the numbers of what is visible under it. [slotsOf] makes the places of a range. Another [series]
 * starts at its newest end again. The [selected] slot shows its value.
 *
 * The values are bars, the last of which is not over yet. [joined] ones are a line from one value to the next
 * with the straight trend only, each of them is final, and their scale does not start at zero. [write] gives a
 * value, with its unit if it has one. Averages have [averageDecimals].
 */
@Composable
fun TimeChart(
    title: String,
    series: Any,
    slotsOf: (ChartRange) -> List<Slot>,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    locale: Locale,
    modifier: Modifier = Modifier,
    joined: Boolean = false,
    write: (value: Double, decimals: Int) -> String = rememberNumberWriter(locale),
    averageDecimals: Int = 1,
) {
    var range by rememberSaveable { mutableStateOf(ChartRange.MONTH) }
    Column(modifier) {
        Segments(
            ChartRange.entries,
            range,
            {
                if (it != range) onSelect(null)
                range = it
            },
            Modifier.padding(horizontal = 12.dp),
        ) {
            Text(
                stringResource(
                    when (it) {
                        ChartRange.WEEK -> R.string.range_week
                        ChartRange.MONTH -> R.string.range_month
                        ChartRange.YEAR -> R.string.range_year
                    },
                ),
                // A word shrinks rather than breaks.
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize),
                softWrap = false,
                maxLines = 1,
            )
        }
        // Each range has its own places, so it starts at its newest end.
        key(series, range) {
            RangeChart(title, slotsOf(range), range, joined, selected, onSelect, locale, write, averageDecimals)
        }
    }
}

@Composable
private fun RangeChart(
    title: String,
    slots: List<Slot>,
    range: ChartRange,
    joined: Boolean,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    locale: Locale,
    write: (Double, Int) -> String,
    averageDecimals: Int,
) {
    val colors = MaterialTheme.colorScheme
    val state = rememberLazyListState()
    val end by remember(slots) { derivedStateOf { state.rightEdge(slots.lastIndex) } }
    val view = remember(slots, end, joined) {
        // The last slot is today or this month, which is not over yet.
        val counted = chartView(slots, range, end, lastUnfinished = !joined)
        if (joined) counted.copy(smoothed = null) else counted
    }
    val first = (end - range.visible + 1).coerceAtLeast(0)
    val visible = slots.subList(first, end + 1)
    val empty = visible.none { shownValue(it.value ?: 0.0) > 0 }

    // A faint vibration on each step of the scroll.
    val host = LocalView.current
    LaunchedEffect(state) {
        snapshotFlow { state.rightEdge(slots.lastIndex) }.drop(1).collect { host.perform(Haptic.STEP) }
    }

    val dates = period(
        visible.first().start,
        visible.last().start,
        if (range == ChartRange.YEAR) "MMMy" else "dMMM",
        locale,
    )
    val heading = stringResource(R.string.date_with_duration, title, dates)

    // Rounded as written, so that the change between them agrees with what is seen.
    val averageValue = view.average.takeUnless { empty }?.let { shownValue(it, averageDecimals) }
    val average = averageValue?.let { write(it, averageDecimals) }
    val best = view.best.takeUnless { empty }?.let { write(it, SHOWN_DECIMALS) }
    val previous = view.previousAverage.takeUnless { empty }?.let { shownValue(it, averageDecimals) }
    val straight = view.straight.takeUnless { empty }
    val smoothed = view.smoothed.takeUnless { empty }

    val direction = straight?.let {
        stringResource(
            when (it.direction) {
                TrendDirection.UP -> R.string.trend_rising
                TrendDirection.DOWN -> R.string.trend_falling
                TrendDirection.FLAT -> R.string.trend_steady
            },
        )
    }
    val trendText = straight?.let { trend ->
        listOfNotNull(direction, trendPercent(trend)?.let { percentText(it, locale) }).joinToString()
    }
    val sentence = trendText?.let {
        stringResource(if (range == ChartRange.YEAR) R.string.trend_of_year else R.string.trend_of_60_days, it)
    }

    Text(
        heading,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 12.dp).semantics { heading() },
        color = colors.onSurfaceVariant,
    )
    val emptyText = stringResource(R.string.chart_no_data)
    val description = listOfNotNull(
        emptyText.takeIf { empty },
        average?.let { "${stringResource(R.string.chart_average)} $it" },
        best?.let { "${stringResource(R.string.chart_best)} $it" },
        sentence,
    ).joinToString(". ")
    Box(
        Modifier.padding(start = 12.dp, end = 12.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Plot(slots, range, joined, state, first..end, view, empty, selected, onSelect, locale, write)
        if (empty) {
            Text(
                emptyText,
                Modifier.padding(bottom = 24.dp, start = 16.dp, end = 16.dp).clearAndSetSemantics {},
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (straight != null || smoothed != null) {
        FlowRow(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (straight != null) {
                Legend(
                    stringResource(if (range == ChartRange.YEAR) R.string.legend_trend_year else R.string.legend_trend_60_days),
                    dashed = true,
                )
            }
            if (smoothed != null) Legend(stringResource(R.string.legend_smoothed), dashed = false)
        }
    }

    val change = previous?.let { before -> averageValue?.let { percentChange(before, it) } }
    val cells: List<@Composable (Modifier) -> Unit> = listOf(
        { Cell(stringResource(R.string.chart_average), average, it) },
        {
            Cell(
                stringResource(
                    when (range) {
                        ChartRange.WEEK -> R.string.chart_previous_week
                        ChartRange.MONTH -> R.string.chart_previous_month
                        ChartRange.YEAR -> R.string.chart_previous_year
                    },
                ),
                previous?.let { value -> write(value, averageDecimals) },
                it,
            ) { change?.let { percent -> Change(percent, locale) } }
        },
        { Cell(stringResource(R.string.chart_best), best, it) },
    )
    val cellsPadding = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp)
    // Three cells side by side would not hold the words of a large font.
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(cellsPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            cells.forEach { it(Modifier.fillMaxWidth()) }
        }
    } else {
        Row(cellsPadding, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cells.forEach { it(Modifier.weight(1f)) }
        }
    }

    if (sentence != null) {
        Text(
            buildAnnotatedString {
                append(sentence.removeSuffix(trendText))
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(trendText) }
            },
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp),
        )
    }
}

/**
 * The drawing and, over it, a row of empty places that scrolls and takes the taps. Item 0 of the row is the
 * last slot, at the right edge.
 */
@Composable
private fun Plot(
    slots: List<Slot>,
    range: ChartRange,
    joined: Boolean,
    state: LazyListState,
    visible: IntRange,
    view: ChartView,
    empty: Boolean,
    selected: LocalDate?,
    onSelect: (LocalDate?) -> Unit,
    locale: Locale,
    write: (Double, Int) -> String,
) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val axisStyle = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
    val tipStyle = MaterialTheme.typography.bodySmall.copy(color = colors.background, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val dayFormat = remember(locale) { formatter("d", locale) }
    val dayMonthFormat = remember(locale) { formatter("dMMM", locale) }
    val monthFormat = remember(locale) { formatter("LLL", locale) }
    val tipFormat = remember(locale, range) { formatter(if (range == ChartRange.YEAR) "LLLy" else "dMMM", locale) }

    // Bars stand on zero and make room for the trends; a joined line is scaled by its values alone.
    val (bottomValue, step) = if (joined) {
        val values = visible.mapNotNull { slots[it].value }
        lineScale(values.minOrNull() ?: 0.0, values.maxOrNull() ?: 0.0)
    } else {
        0.0 to gridStep(
            visible.maxOf { index ->
                maxOf(
                    slots[index].value ?: 0.0,
                    view.straight?.line?.get(index) ?: 0.0,
                    view.smoothed?.get(index) ?: 0.0,
                )
            },
        )
    }
    val bottom by animateFloatAsState(bottomValue.toFloat(), label = "bottom")
    val top by animateFloatAsState((bottomValue + step * GRID_LINES).toFloat(), label = "top")
    // The bars grow from the axis when the range is switched.
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(200)) }

    // Scrolling draws every frame, so texts are measured and lines are taken apart only when they change.
    val gridTexts = remember(bottomValue, step, locale, axisStyle, measurer) {
        (1..GRID_LINES).map { measurer.measure(numberText(bottomValue + step * it, 0, locale), axisStyle) }
    }
    // The dates under the axis by slot, each measured when it first comes into view.
    val dateTexts = remember(slots, range, locale, axisStyle, measurer) { HashMap<Int, TextLayoutResult>() }
    // Rounding allocates, so it is not done while drawing.
    val heights = remember(slots) { slots.map { slot -> slot.value?.let(::shownValue) } }
    // The places a joined line goes through.
    val places = remember(heights) { heights.indices.filter { heights[it] != null } }
    val chosen = remember(slots, selected) {
        slots.indices.firstOrNull { slots[it].start == selected && (heights[it] ?: 0.0) > 0 }
    }
    val tip = remember(slots, chosen, range, locale, write, tipStyle, measurer) {
        chosen?.let {
            val text = "${write(slots[it].value!!, SHOWN_DECIMALS)} · ${tipFormat.format(slots[it].start)}"
            measurer.measure(text, tipStyle)
        }
    }
    val straight = remember(view) { view.straight?.line?.let(::LinePoints)?.takeIf { it.values.isNotEmpty() } }
    val smoothed = remember(view) { view.smoothed?.let(::LinePoints)?.takeIf { it.values.isNotEmpty() } }
    val axisWidth = with(density) { gridTexts.maxOf { it.size.width }.toDp() } + 6.dp
    val labelHeight = with(density) { axisStyle.lineHeight.toDp() }

    BoxWithConstraints(Modifier.fillMaxWidth().height(PLOT_HEIGHT + 6.dp + labelHeight)) {
        // Whole pixels, so that exactly the visible places fill the row.
        val slotPx = (constraints.maxWidth - with(density) { axisWidth.roundToPx() }) / range.visible
        val plotWidth = (slotPx * range.visible).toFloat()
        val slotWidth = with(density) { slotPx.toDp() }

        Canvas(Modifier.matchParentSize()) {
            val floor = PLOT_HEIGHT.toPx()
            fun y(value: Double) = floor - ((value - bottom) / (top - bottom)).toFloat() * floor
            (1..GRID_LINES).forEach { line ->
                val at = floor - floor * line / GRID_LINES
                drawLine(extra.line, Offset(0f, at), Offset(plotWidth, at), 1.dp.toPx())
                val text = gridTexts[line - 1]
                drawText(text, topLeft = Offset(plotWidth + 6.dp.toPx(), at - text.size.height / 2))
            }

            val shown = state.layoutInfo.visibleItemsInfo.firstOrNull() ?: return@Canvas
            // The row is reversed: offsets are counted from its right edge.
            val shownCenter = plotWidth - shown.offset - slotPx / 2f
            val shownSlot = slots.lastIndex - shown.index
            fun x(index: Int) = shownCenter + (index - shownSlot) * slotPx
            // One more on each side is partly seen while scrolling.
            val drawn = (shownSlot - range.visible - 1).coerceAtLeast(0)..(shownSlot + 1).coerceAtMost(slots.lastIndex)

            var labelLeft = Float.MAX_VALUE
            for (index in drawn.last downTo drawn.first) {
                val date = slots[index].start
                val label = axisLabel(date, range) ?: continue
                val text = dateTexts.getOrPut(index) {
                    val written = when (label) {
                        AxisLabel.DAY -> dayFormat.format(date)
                        AxisLabel.DAY_AND_MONTH -> dayMonthFormat.format(date)
                        // Three letters, as a fourth would leave no room for every month.
                        AxisLabel.MONTH -> monthFormat.format(date).take(3)
                    }
                    measurer.measure(written, axisStyle)
                }
                val left = x(index) - text.size.width / 2
                // A large font leaves no room for every date.
                if (x(index) in 0f..plotWidth && left + text.size.width + 4.dp.toPx() <= labelLeft) {
                    drawText(text, topLeft = Offset(left, floor + 6.dp.toPx()))
                    labelLeft = left
                }
            }

            if (empty) return@Canvas
            // A dot at the top of the scale reaches above the plot. A line to a value outside the scale is cut.
            clipRect(
                top = if (joined) -DOT_RADIUS.toPx() else 0f,
                right = plotWidth,
                bottom = if (joined) floor + DOT_RADIUS.toPx() else size.height,
            ) {
                if (joined) {
                    drawJoined(places, drawn, chosen, extra.bar, colors.onSurface) {
                        Offset(x(it), floor - (floor - y(heights[it]!!)) * grown.value)
                    }
                } else {
                    drawn.forEach { index ->
                        val value = heights[index] ?: return@forEach
                        drawBar(
                            x(index),
                            y(value * grown.value),
                            floor,
                            barWidth(range).toPx().coerceAtMost(slotPx - 1.dp.toPx()),
                            zero = value == 0.0,
                            outlined = index == slots.lastIndex,
                            color = if (index == chosen) colors.onSurface else extra.bar,
                            zeroColor = colors.onSurfaceVariant.copy(alpha = 0.35f),
                        )
                    }
                }
                chosen?.let {
                    drawLine(colors.onSurface.copy(alpha = 0.3f), Offset(x(it), 0f), Offset(x(it), floor), 1.dp.toPx())
                }
                straight?.let { line ->
                    val color = colors.onSurface.copy(alpha = 0.75f)
                    drawTrend(line.values, color, dashed = true, floor) { i, value ->
                        Offset(x(line.places[i]), y(value.toDouble()))
                    }
                }
                smoothed?.let { line ->
                    val at = { i: Int, value: Float -> Offset(x(line.places[i]), y(value.toDouble())) }
                    drawTrend(line.values, colors.surfaceContainer, dashed = false, floor, 6.dp, at)
                    drawTrend(line.values, extra.smooth, dashed = false, floor, 2.5.dp, at)
                }
            }
            if (chosen != null && tip != null && x(chosen) in 0f..plotWidth) {
                val barTop = y(heights[chosen] ?: 0.0)
                drawTip(tip, x(chosen), barTop, plotWidth, colors.onSurface, below = joined)
            }
        }

        LazyRow(
            modifier = Modifier.width(slotWidth * range.visible).height(PLOT_HEIGHT),
            state = state,
            reverseLayout = true,
            flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        ) {
            items(slots.size) { item ->
                val slot = slots[slots.lastIndex - item]
                val place = Modifier.width(slotWidth).fillMaxHeight()
                val value = slot.value
                // A place without a value is nothing to tap or to read.
                if (value == null) {
                    Box(place)
                    return@items
                }
                val spoken = "${tipFormat.format(slot.start)}, ${write(value, SHOWN_DECIMALS)}"
                Box(
                    place
                        .clickable(enabled = !empty, interactionSource = null, indication = null) {
                            onSelect(slot.start.takeIf { it != selected && shownValue(value) > 0 })
                        }
                        .semantics { contentDescription = spoken },
                )
            }
        }
    }
}

private fun barWidth(range: ChartRange) = when (range) {
    ChartRange.WEEK -> 24.dp
    ChartRange.MONTH -> 7.dp
    ChartRange.YEAR -> 16.dp
}

/** A bar from [floor] to [top] around [center]; zero is a dot, an unfinished bar only tinted and outlined. */
private fun DrawScope.drawBar(
    center: Float,
    top: Float,
    floor: Float,
    width: Float,
    zero: Boolean,
    outlined: Boolean,
    color: Color,
    zeroColor: Color,
) {
    if (zero) {
        drawCircle(zeroColor, 2.dp.toPx(), Offset(center, floor - 2.dp.toPx()))
        return
    }
    val stroke = 2.dp.toPx()
    // Half of the stroke lies outside the shape, so an outline is drawn smaller.
    val inset = if (outlined) stroke / 2 else 0f
    val topLeft = Offset(center - width / 2 + inset, top + inset)
    val size = Size(width - inset * 2, (floor - top - inset * 2).coerceAtLeast(0f))
    val corner = CornerRadius(width / 2)
    drawRoundRect(color, topLeft, size, corner, alpha = if (outlined) 0.25f else 1f)
    if (outlined) drawRoundRect(color, topLeft, size, corner, style = Stroke(stroke))
}

/**
 * A dot at each of the [places] and a line to the next one, however far that is. Only what reaches into the
 * [drawn] slots is drawn.
 */
private inline fun DrawScope.drawJoined(
    places: List<Int>,
    drawn: IntRange,
    chosen: Int?,
    color: Color,
    chosenColor: Color,
    at: (place: Int) -> Offset,
) {
    for (i in places.indices) {
        val place = places[i]
        val next = places.getOrNull(i + 1)
        if (next != null && next >= drawn.first && place <= drawn.last) {
            drawLine(color, at(place), at(next), 3.dp.toPx(), StrokeCap.Round)
        }
        if (place in drawn) drawCircle(if (place == chosen) chosenColor else color, DOT_RADIUS.toPx(), at(place))
    }
}

/** The points of [line] that are there and the slots they belong to. */
private class LinePoints(line: List<Double?>) {
    val places = line.indices.filter { line[it] != null }
    val values = places.map { line[it]!! }
}

private fun DrawScope.drawTip(
    text: TextLayoutResult,
    center: Float,
    barTop: Float,
    plotWidth: Float,
    color: Color,
    below: Boolean,
) {
    val height = maxOf(30.dp.toPx(), text.size.height + 8.dp.toPx())
    val width = text.size.width + 24.dp.toPx()
    val left = (center - width / 2).coerceIn(0f, (plotWidth - width).coerceAtLeast(0f))
    val top = tipTop(barTop, height, 6.dp.toPx(), below)
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(height / 2))
    drawText(text, topLeft = Offset(left + 12.dp.toPx(), top + (height - text.size.height) / 2))
}

@Composable
private fun Legend(text: String, dashed: Boolean) {
    val color = if (dashed) MaterialTheme.colorScheme.onSurface else LocalExtraColors.current.smooth
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(22.dp, 3.dp)) {
            val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null
            drawLine(
                color,
                Offset(0f, center.y),
                Offset(size.width, center.y),
                (if (dashed) 2.dp else 2.5.dp).toPx(),
                pathEffect = dash,
            )
        }
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Cell(label: String, value: String?, modifier: Modifier, badge: @Composable () -> Unit = {}) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Text(value ?: "–", style = MaterialTheme.typography.titleLarge)
        badge()
    }
}

/** The change since the same time before; more is better. */
@Composable
private fun Change(percent: Int, locale: Locale) {
    val extra = LocalExtraColors.current
    val (background, ink) = when {
        percent > 0 -> extra.good to extra.onGood
        percent < 0 -> extra.warn to extra.onWarn
        else -> extra.surface2 to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier
            .heightIn(min = 22.dp)
            .background(background, RoundedCornerShape(13.dp))
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (percent != 0) {
            Icon(
                painterResource(if (percent > 0) R.drawable.ic_trend_up else R.drawable.ic_trend_down),
                contentDescription = null,
                Modifier.size(14.dp),
                tint = ink,
            )
        }
        Text(percentText(percent, locale), color = ink, style = MaterialTheme.typography.bodySmall)
    }
}
