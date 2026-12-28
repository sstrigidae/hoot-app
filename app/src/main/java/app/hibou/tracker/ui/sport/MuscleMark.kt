package app.hibou.tracker.ui.sport

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.ui.theme.LocalExtraColors

private fun path(data: String) = PathParser().parsePathString(data).toPath()

private fun paths(side: Map<MuscleZone, List<String>>) = side.mapValues { (_, outlines) -> outlines.map(::path) }

private val silhouette by lazy { path(BodyMapPaths.SILHOUETTE) }
private val front by lazy { paths(BodyMapPaths.front) }
private val back by lazy { paths(BodyMapPaths.back) }

/** The square of the body map that shows a zone. */
private class Window(val fromBack: Boolean, val x: Float, val y: Float, val size: Float)

private fun window(zone: MuscleZone) = when (zone) {
    MuscleZone.CHEST, MuscleZone.FRONT_DELT, MuscleZone.SIDE_DELT -> Window(false, 36f, 50f, 128f)
    MuscleZone.BICEPS -> Window(false, 26f, 74f, 148f)
    MuscleZone.FOREARMS -> Window(false, 20f, 80f, 160f)
    MuscleZone.CORE -> Window(false, 36f, 98f, 128f)
    MuscleZone.QUADS -> Window(false, 36f, 190f, 128f)
    MuscleZone.TRAPS, MuscleZone.REAR_DELT -> Window(true, 36f, 50f, 128f)
    MuscleZone.LATS -> Window(true, 36f, 56f, 128f)
    MuscleZone.LOWER_BACK -> Window(true, 36f, 98f, 128f)
    MuscleZone.TRICEPS -> Window(true, 26f, 66f, 148f)
    MuscleZone.GLUTES -> Window(true, 36f, 172f, 128f)
    MuscleZone.HAMSTRINGS -> Window(true, 36f, 212f, 128f)
    MuscleZone.CALVES -> Window(true, 36f, 284f, 128f)
}

/** A round cut-out of the body map around [focus] with [zones] filled in. */
@Composable
fun MuscleMark(zones: Set<MuscleZone>, focus: MuscleZone, size: Dp, modifier: Modifier = Modifier) {
    val colors = LocalExtraColors.current
    val window = window(focus)
    Canvas(modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.background)) {
        val scale = this.size.width / window.size
        withTransform({
            scale(scale, scale, Offset.Zero)
            translate(-window.x, -window.y)
        }) {
            val side = if (window.fromBack) back else front
            val fill = { zone: MuscleZone -> if (zone in zones) colors.heatHigh else colors.zoneIdle }
            half(side, colors.silhouette, fill)
            scale(-1f, 1f, Offset(BodyMapPaths.MIRROR_AXIS_X, 0f)) { half(side, colors.silhouette, fill) }
        }
    }
}

private fun DrawScope.half(side: Map<MuscleZone, List<Path>>, body: Color, fill: (MuscleZone) -> Color) {
    drawPath(silhouette, body)
    side.forEach { (zone, outlines) ->
        outlines.forEach {
            drawPath(it, fill(zone))
            drawPath(it, body, style = Stroke(width = 2f, join = StrokeJoin.Round))
        }
    }
}
