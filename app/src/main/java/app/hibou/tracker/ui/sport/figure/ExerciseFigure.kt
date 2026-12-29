package app.hibou.tracker.ui.sport.figure

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.ui.theme.LocalExtraColors
import kotlin.math.min

private const val SPEED = 1.3

/** The colours of the figure from the theme; [card] is what it is drawn on. */
@Composable
fun figurePalette(card: Color): FigurePalette {
    val colors = LocalExtraColors.current
    return FigurePalette(
        card = card.toArgb(),
        sil = colors.silhouette.toArgb(),
        zone0 = colors.zoneIdle.toArgb(),
        primary = colors.heatHigh.toArgb(),
        secondary = colors.heatLow.toArgb(),
        minor = colors.figureMinor.toArgb(),
        gear = colors.gear.toArgb(),
        gear2 = colors.gear2.toArgb(),
        steel = colors.steel.toArgb(),
        floor = colors.floor.toArgb(),
    )
}

/** Whether the system shows animations; without them the figure starts still. */
@Composable
fun animationsOn(): Boolean = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f

/**
 * The moving figure of an exercise with the name of the phase under it. It moves only while
 * [playing], on the screen and with the app in front.
 */
@Composable
fun ExerciseFigure(
    figures: Figures,
    exercise: FigureExercise,
    zones: Map<MuscleZone, Involvement>,
    palette: FigurePalette,
    description: String,
    language: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val drawer = remember(figures) { FigureDrawer(figures) }
    val path = remember { Path() }
    // The canvas reads it only while drawing, so a frame does not recompose anything.
    val time = remember(exercise) { mutableDoubleStateOf(0.0) }
    val phase by remember(exercise) {
        derivedStateOf { exercise.phases[positionAt(exercise, time.doubleValue).toInt()] }
    }
    var visible by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(exercise, playing, visible, lifecycle) {
        if (!playing || !visible) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    time.doubleValue += min(0.1, (now - last) / 1e9) * SPEED
                    last = now
                }
            }
        }
    }

    Column(modifier.onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }) {
        Canvas(Modifier.fillMaxWidth().weight(1f).semantics { contentDescription = description }) {
            val (left, top, width, height) = exercise.box
            val now = time.doubleValue
            val pose = poseAt(exercise, now)
            val y = exercise.follow?.let { -(pose.hip!![1] + it) } ?: top // the camera follows the hips
            val k = min(size.width / width, size.height / height).toFloat()
            withTransform({
                translate((size.width - width.toFloat() * k) / 2, (size.height - height.toFloat() * k) / 2)
                scale(k, k, Offset.Zero)
                clipRect(0f, 0f, width.toFloat(), height.toFloat())
                translate(-left.toFloat(), -y.toFloat())
            }) {
                val activation = activationAt(exercise, positionAt(exercise, now))
                drawer.draw(ScopePen(this, path), exercise, zones, pose, palette, activation)
            }
        }
        Text(
            phase.get(language),
            Modifier.fillMaxWidth().padding(top = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            minLines = 2,
            maxLines = 2,
        )
    }
}

/** Draws on a Compose canvas; one [path] is filled again for every shape. */
private class ScopePen(private val scope: DrawScope, private val path: Path) : Pen {
    private fun build(shape: Outline) = path.also { shape.addTo(it) }

    private fun offset(v: V) = Offset(v.x.toFloat(), v.y.toFloat())

    override fun fill(shape: Outline, color: Int) = scope.drawPath(build(shape), Color(color))

    override fun stroke(shape: Outline, color: Int, width: Double) =
        scope.drawPath(build(shape), Color(color), style = Stroke(width.toFloat(), join = StrokeJoin.Round))

    override fun line(a: V, b: V, width: Double, color: Int, round: Boolean) = scope.drawLine(
        Color(color), offset(a), offset(b), width.toFloat(), if (round) StrokeCap.Round else StrokeCap.Butt,
    )

    override fun disc(center: V, radius: Double, color: Int) =
        scope.drawCircle(Color(color), radius.toFloat(), offset(center))

    override fun ring(center: V, radius: Double, width: Double, color: Int) =
        scope.drawCircle(Color(color), radius.toFloat(), offset(center), style = Stroke(width.toFloat()))

    override fun oval(center: V, radiusX: Double, radiusY: Double, color: Int) = scope.drawOval(
        Color(color),
        Offset((center.x - radiusX).toFloat(), (center.y - radiusY).toFloat()),
        Size((radiusX * 2).toFloat(), (radiusY * 2).toFloat()),
    )

    override fun turned(degrees: Double, pivot: V, paint: () -> Unit) =
        scope.withTransform({ rotate(degrees.toFloat(), offset(pivot)) }) { paint() }

    override fun clipped(left: Double, top: Double, width: Double, height: Double, paint: () -> Unit) =
        scope.withTransform({
            clipRect(left.toFloat(), top.toFloat(), (left + width).toFloat(), (top + height).toFloat())
        }) { paint() }
}
