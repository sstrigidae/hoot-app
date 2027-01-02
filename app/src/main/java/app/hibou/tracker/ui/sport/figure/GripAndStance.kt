package app.hibou.tracker.ui.sport.figure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import app.hibou.tracker.ui.theme.LocalExtraColors

/** The paths of a drawing and of the parts it uses, by their SVG text. */
internal fun CloseUps.paths(drawing: CloseUpDrawing): Map<String, Path> =
    (drawing.ops + drawing.ops.flatMap { op -> op.use?.let(parts::getValue).orEmpty() })
        .mapNotNull { it.d }
        .associateWith { PathParser().parsePathString(it).toPath() }

/**
 * A text of a drawing and where its top left corner goes. Its size is in the units of the drawing,
 * so it grows with the picture and not with the font setting.
 */
internal fun Density.placeText(
    measurer: TextMeasurer,
    op: CloseUpOp,
    text: String,
    color: Color,
): Pair<TextLayoutResult, Offset> {
    val weight = if (op.b) FontWeight.SemiBold else FontWeight.Normal
    val result = measurer.measure(
        text,
        TextStyle(color = color, fontSize = op.size.toSp(), fontWeight = weight),
        softWrap = false,
        density = this,
    )
    val shift = when (op.a) {
        "middle" -> result.size.width / 2f
        "end" -> result.size.width.toFloat()
        else -> 0f
    }
    return result to Offset(op.x - shift, op.y - result.firstBaseline)
}

internal fun DrawScope.drawCloseUp(
    closeUps: CloseUps,
    drawing: CloseUpDrawing,
    paths: Map<String, Path>,
    language: String,
    measurer: TextMeasurer,
    color: (String) -> Color,
) {
    fun draw(op: CloseUpOp) {
        if (op.use != null) {
            val (a, b, c, d, e) = op.m!!
            val matrix = Matrix().apply {
                this[0, 0] = a
                this[0, 1] = b
                this[1, 0] = c
                this[1, 1] = d
                this[3, 0] = e
                this[3, 1] = op.m[5]
            }
            withTransform({ transform(matrix) }) { closeUps.parts.getValue(op.use).forEach(::draw) }
        } else if (op.t != null) {
            val text = closeUps.strings.getValue(op.t).get(language)
            val (result, topLeft) = placeText(measurer, op, text, color(op.c!!))
            drawText(result, topLeft = topLeft)
        } else {
            val path = paths.getValue(op.d!!)
            op.f?.let { drawPath(path, color(it), op.o) }
            op.s?.let {
                val dashes = op.dash?.let { dash -> PathEffect.dashPathEffect(dash.toFloatArray()) }
                val stroke = Stroke(op.w, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashes)
                drawPath(path, color(it), op.o, stroke)
            }
        }
    }
    scale(size.width / closeUps.viewBox[0], Offset.Zero) { drawing.ops.forEach(::draw) }
}

/** How the hands hold or the feet stand: the drawing and what it shows in words. */
@Composable
fun GripAndStance(closeUps: CloseUps, id: String, language: String, modifier: Modifier = Modifier) {
    val drawing = closeUps.drawings.getValue(id)
    val theme = if (isSystemInDarkTheme()) 1 else 0
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = LocalExtraColors.current.accent
    val paths = remember(drawing) { closeUps.paths(drawing) }
    val measurer = rememberTextMeasurer()
    fun words(key: String) = closeUps.strings.getValue(key).get(language)
    val description = "${words(drawing.title)}: ${words(drawing.text)}. ${words(drawing.hint)}"

    Column(modifier.fillMaxWidth()) {
        // Clipped: the forearms run past the bottom edge.
        Canvas(
            Modifier.fillMaxWidth()
                .aspectRatio(closeUps.viewBox[0] / closeUps.viewBox[1])
                .clipToBounds()
                .semantics { contentDescription = description },
        ) {
            drawCloseUp(closeUps, drawing, paths, language, measurer) { token ->
                when (token) {
                    "ink" -> ink
                    "muted" -> muted
                    "accent" -> accent
                    else -> Color(closeUps.colors.getValue(token)[theme].toColorInt())
                }
            }
        }
        Text(words(drawing.title), Modifier.padding(top = 4.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(words(drawing.text), fontSize = 14.sp, lineHeight = 1.15.em)
        Text(words(drawing.hint), color = muted, fontSize = 12.sp)
    }
}
