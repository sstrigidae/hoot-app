package app.hibou.tracker.ui.sport.figure

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.ui.theme.LocalExtraColors
import kotlin.coroutines.coroutineContext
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

/**
 * The moving side view of an exercise. It moves only while it is on the screen and the app is in
 * front; with animations turned off in the system it stands still.
 */
@Composable
fun ExerciseFigure(
    figures: Figures,
    exercise: FigureExercise,
    zones: Map<MuscleZone, Involvement>,
    palette: FigurePalette,
    description: String,
    modifier: Modifier = Modifier,
) {
    val drawer = remember(figures) { FigureDrawer(figures) }
    val path = remember { Path() }
    // Read only while drawing, so a frame does not recompose anything.
    val time = remember(exercise) { mutableDoubleStateOf(0.0) }
    var visible by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(exercise, visible, lifecycle) {
        if (!visible || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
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

    Canvas(
        modifier
            .onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
            .semantics { contentDescription = description },
    ) {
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
}

/** Draws on a Compose canvas; one [path] is filled again for every shape. */
private class ScopePen(private val scope: DrawScope, private val path: Path) : Pen {
    private fun build(shape: Outline): Path {
        val p = shape.points
        path.rewind()
        var i = 0
        fun x() = p[i].toFloat()
        fun y() = p[i + 1].toFloat()
        val verbs = shape.verbs
        if (verbs == null) {
            path.moveTo(x(), y())
            for (next in 2 until p.size step 2) {
                i = next
                path.lineTo(x(), y())
            }
            path.close()
        } else {
            for (verb in verbs) {
                when (verb) {
                    'M' -> path.moveTo(x(), y())
                    'L' -> path.lineTo(x(), y())
                    'C' -> path.cubicTo(
                        x(), y(), p[i + 2].toFloat(), p[i + 3].toFloat(), p[i + 4].toFloat(), p[i + 5].toFloat(),
                    )
                    else -> path.close()
                }
                i += when (verb) {
                    'C' -> 6
                    'Z' -> 0
                    else -> 2
                }
            }
        }
        return path
    }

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
}
