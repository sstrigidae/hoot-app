package app.hibou.tracker.ui.sport.figure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R
import app.hibou.tracker.ui.theme.LocalExtraColors

private val tierNames = listOf(R.string.tier_strong, R.string.tier_medium, R.string.tier_light)

/**
 * The working muscles up close: still pictures with labels, what is special about the exercise and
 * the muscles by how much they take part. Tapping a muscle of the list shows it alone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MuscleCloseUp(anatomy: Anatomy, detail: Detail, language: String, modifier: Modifier = Modifier) {
    var view by rememberSaveable(detail) { mutableStateOf(detail.views.first()) }
    var picked by rememberSaveable(detail) { mutableStateOf<String?>(null) }
    val colors = LocalExtraColors.current
    val tiers = listOf(colors.tierStrong, colors.tierMedium, colors.tierLight)
    val scheme = MaterialTheme.colorScheme

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (detail.views.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                detail.views.forEach { name ->
                    FilterChip(
                        selected = view == name,
                        onClick = { view = name },
                        label = { Text(anatomy.views.getValue(name).tab.get(language)) },
                    )
                }
            }
        }
        val window = anatomy.views.getValue(view)
        val drawing = remember(anatomy, view) { closeDrawing(anatomy, view) }
        val labels = remember(window, detail, picked, language) {
            callouts(window, detail.weights, picked, language)
        }
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelSmall
        val path = remember { Path() }
        val description = stringResource(R.string.close_up_description, window.tab.get(language))
        Canvas(
            Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .aspectRatio(320f / 270f)
                .clipToBounds() // a window shows only its part of the body
                .semantics { contentDescription = description },
        ) {
            val k = size.width / 320
            fun offset(v: V) = Offset(v.x.toFloat() * k, v.y.toFloat() * k)
            fun build(outline: Outline, into: Path = path) = into.also {
                outline.addTo(it, k)
            }
            drawing.skin.forEach { drawPath(build(it), colors.silhouette) }
            drawing.muscles.forEach { shape ->
                val weight = detail.weights[shape.muscle]
                val fill = if (weight != null) tiers[tierOf(weight)] else colors.zoneIdle
                val alpha = if (picked != null && picked != shape.muscle && weight != null) 0.2f else 1f
                val chosen = picked == shape.muscle
                val outline = build(shape.outline)
                drawPath(outline, fill, alpha)
                // Widths stay the same whatever the window stretches.
                drawPath(
                    outline,
                    if (chosen) scheme.onSurface else scheme.surfaceContainer,
                    alpha,
                    Stroke((if (chosen) 2.2f else 1.4f).dp.toPx(), join = StrokeJoin.Round),
                )
                clipPath(outline) {
                    shape.fibres.forEach { (from, to) ->
                        drawLine(scheme.surfaceContainer, offset(from), offset(to), 1.dp.toPx(), alpha = 0.45f)
                    }
                }
            }
            // The words grow with the window, not with the font setting; the list below does that.
            val wordStyle = style.copy(
                fontSize = (11.5f * k).toSp(),
                lineHeight = (12 * k).toSp(),
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            )
            labels.forEach {
                drawLabel(measurer, it, k, wordStyle, scheme.onSurface, scheme.surfaceContainer)
            }
        }
        Text(detail.text.get(language), fontSize = 15.sp, lineHeight = 21.sp)
        Column {
            detail.weights.entries.sortedByDescending { it.value }.forEach { (muscle, weight) ->
                val chosen = picked == muscle
                val tier = tierOf(weight)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (chosen) scheme.secondaryContainer else Color.Transparent)
                        .selectable(chosen) {
                            picked = if (chosen) null else muscle
                            picked?.let { m ->
                                detail.views.firstOrNull { m in anatomy.views.getValue(it).marks }?.let { view = it }
                            }
                        }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ink = if (chosen) scheme.onSecondaryContainer else scheme.onSurface
                    Box(Modifier.size(14.dp).background(tiers[tier], CircleShape))
                    FlowRow(Modifier.weight(1f), itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(
                            anatomy.names.getValue(muscle).get(language),
                            Modifier.weight(1f).widthIn(min = 180.dp).padding(end = 8.dp),
                            color = ink,
                            fontSize = 14.sp,
                        )
                        Text(stringResource(tierNames[tier]), color = ink, fontSize = 14.sp)
                    }
                }
            }
        }
        Text(stringResource(R.string.close_up_approximate), color = scheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

/**
 * The line to the muscle and the words of its label one under another, with an edge of the
 * background so other lines do not cross them.
 */
private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    label: Callout,
    k: Float,
    style: TextStyle,
    ink: Color,
    edge: Color,
) {
    val words = label.words.map { measurer.measure(it, style, softWrap = false) }
    val x = label.textX.toFloat() * k
    // The line starts where the words really end: the app's font is not the prototype's.
    val widest = words.maxOf { it.size.width }
    val from = Offset(if (label.side < 0) x + widest else x - widest, label.top.toFloat() * k)
    val to = Offset(label.point.x.toFloat() * k, label.point.y.toFloat() * k)
    drawLine(ink, from, to, k)
    drawCircle(ink, 2.5f * k, to)
    val first = label.top + if (label.words.size > 1) -1 else 4
    words.forEachIndexed { i, text ->
        val left = if (label.side < 0) x else x - text.size.width
        val topLeft = Offset(left, (first + i * 12).toFloat() * k - text.firstBaseline)
        drawText(text, edge, topLeft, drawStyle = Stroke(3 * k, join = StrokeJoin.Round))
        drawText(text, ink, topLeft, drawStyle = Fill)
    }
}
