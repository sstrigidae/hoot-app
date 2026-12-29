package app.hibou.tracker.ui.sport

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.mostLoaded
import app.hibou.tracker.domain.sport.notLoaded
import app.hibou.tracker.ui.theme.LocalExtraColors
import kotlin.math.min

private fun path(data: String) = PathParser().parsePathString(data).toPath()

private fun paths(side: Map<MuscleZone, List<String>>) = side.mapValues { (_, outlines) -> outlines.map(::path) }

private val silhouette by lazy { path(BodyMapPaths.SILHOUETTE) }
private val front by lazy { paths(BodyMapPaths.front) }
private val back by lazy { paths(BodyMapPaths.back) }

/** Draws the whole body, seen from the front or from the back, in the units of the view box. */
internal fun DrawScope.body(fromBack: Boolean, base: Color, fill: (MuscleZone) -> Color) {
    val side = if (fromBack) back else front
    half(side, base, fill)
    scale(-1f, 1f, Offset(BodyMapPaths.MIRROR_AXIS_X, 0f)) { half(side, base, fill) }
}

private fun DrawScope.half(side: Map<MuscleZone, List<Path>>, base: Color, fill: (MuscleZone) -> Color) {
    drawPath(silhouette, base)
    side.forEach { (zone, outlines) ->
        outlines.forEach {
            drawPath(it, fill(zone))
            drawPath(it, base, style = Stroke(width = 2f, join = StrokeJoin.Round))
        }
    }
}

/** The body from the front and from the back as a heat map; [intensity] is from 0 to 1. */
@Composable
fun BodyMap(intensity: Map<MuscleZone, Float>, modifier: Modifier = Modifier) {
    val colors = LocalExtraColors.current
    val fill = { zone: MuscleZone ->
        val value = intensity[zone] ?: 0f
        if (value == 0f) colors.zoneIdle else lerp(colors.heatLow, colors.heatHigh, value)
    }
    val description = description(intensity)
    BodyFigures(modifier.semantics { contentDescription = description }, fill)
}

/** The body from the front and from the back, side by side. */
@Composable
internal fun BodyFigures(modifier: Modifier = Modifier, fill: (MuscleZone) -> Color) {
    val silhouetteColor = LocalExtraColors.current.silhouette
    Row(
        modifier
            .wrapContentWidth()
            .widthIn(max = 316.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        val viewBox = BodyMapPaths.viewBox
        listOf(false, true).forEach { fromBack ->
            Canvas(Modifier.weight(1f).fillMaxHeight()) {
                val scale = min(size.width / viewBox.width, size.height / viewBox.height)
                withTransform({
                    translate((size.width - viewBox.width * scale) / 2, (size.height - viewBox.height * scale) / 2)
                    scale(scale, scale, Offset.Zero)
                    translate(-viewBox.left, -viewBox.top)
                }) {
                    body(fromBack, silhouetteColor, fill)
                }
            }
        }
    }
}

@Composable
private fun description(intensity: Map<MuscleZone, Float>): String {
    val most = names(mostLoaded(intensity))
    val none = names(notLoaded(intensity))
    return listOfNotNull(
        if (most.isEmpty()) null else stringResource(R.string.map_most_loaded, most),
        if (none.isEmpty()) null else stringResource(R.string.map_not_loaded, none),
    ).joinToString(" ")
}

@Composable
internal fun names(zones: List<MuscleZone>): String = zones.map { stringResource(zoneName(it)) }.joinToString()

@StringRes
internal fun zoneName(zone: MuscleZone) = when (zone) {
    MuscleZone.CHEST -> R.string.zone_chest
    MuscleZone.FRONT_DELT -> R.string.zone_front_delt
    MuscleZone.SIDE_DELT -> R.string.zone_side_delt
    MuscleZone.REAR_DELT -> R.string.zone_rear_delt
    MuscleZone.TRAPS -> R.string.zone_traps
    MuscleZone.LATS -> R.string.zone_lats
    MuscleZone.LOWER_BACK -> R.string.zone_lower_back
    MuscleZone.BICEPS -> R.string.zone_biceps
    MuscleZone.TRICEPS -> R.string.zone_triceps
    MuscleZone.FOREARMS -> R.string.zone_forearms
    MuscleZone.CORE -> R.string.zone_core
    MuscleZone.GLUTES -> R.string.zone_glutes
    MuscleZone.QUADS -> R.string.zone_quads
    MuscleZone.HAMSTRINGS -> R.string.zone_hamstrings
    MuscleZone.CALVES -> R.string.zone_calves
}
