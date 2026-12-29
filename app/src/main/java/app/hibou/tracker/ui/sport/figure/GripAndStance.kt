package app.hibou.tracker.ui.sport.figure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.ui.theme.LocalExtraColors

private val MARK = Color(0xFF5A4B49)

/** How the hands hold or the feet stand: the drawing of the prototype and what it shows in words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GripAndStance(grip: Grip, language: String, modifier: Modifier = Modifier) {
    val body = LocalExtraColors.current.silhouette
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val paths = remember(grip) { grip.shapes.map { PathParser().parsePathString(it.d).toPath() } }
    val description = "${grip.title.get(language)}: ${grip.text.get(language)}"

    // The words go under the drawing when they do not fit beside it.
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(Modifier.size(180.dp, 72.dp).semantics { contentDescription = description }) {
            scale(size.width / 200, Offset.Zero) {
                grip.shapes.zip(paths).forEach { (shape, path) ->
                    val (a, b, c, d, e) = shape.matrix.map { it.toFloat() }
                    val matrix = Matrix().apply {
                        this[0, 0] = a
                        this[0, 1] = b
                        this[1, 0] = c
                        this[1, 1] = d
                        this[3, 0] = e
                        this[3, 1] = shape.matrix[5].toFloat()
                    }
                    fun line(color: Color, width: Float, dashes: PathEffect? = null) = drawPath(
                        path,
                        color,
                        shape.opacity.toFloat(),
                        Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashes),
                    )
                    withTransform({ transform(matrix) }) {
                        when (shape.cls) {
                            "hand" -> {
                                drawPath(path, body)
                                line(ink, 1.2f)
                            }
                            "bar" -> line(muted, 5f)
                            "plate" -> line(muted, 8f)
                            "mark" -> line(MARK, 1.2f)
                            "dot" -> drawPath(path, MARK)
                            "guide" -> line(muted, 1f, PathEffect.dashPathEffect(floatArrayOf(3f, 4f)))
                        }
                    }
                }
            }
        }
        Column(Modifier.widthIn(min = 120.dp).weight(1f)) {
            Text(grip.title.get(language), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(grip.text.get(language), fontSize = 14.sp)
            Text(grip.hint.get(language), color = muted, fontSize = 12.sp)
        }
    }
}
