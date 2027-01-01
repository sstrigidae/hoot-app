package app.hibou.tracker.ui.addiction.journey

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Journey
import app.hibou.tracker.ui.common.OWL_HEIGHT
import app.hibou.tracker.ui.common.OwlPicture
import app.hibou.tracker.ui.theme.LocalExtraColors

/**
 * The owl on its journey, as high as [modifier] makes it: at least the path, which stays at the bottom. Only
 * decoration: the streak and the record are said by the numbers next to it.
 */
@Composable
internal fun JourneyCard(journey: Journey, streakDays: Long, @DrawableRes owl: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val style = MaterialTheme.typography.bodySmall
    val texts = SceneTexts(
        top = stringResource(R.string.journey_days, journey.top),
        record = when {
            journey.newRecord -> stringResource(R.string.journey_new_record)
            journey.topIsRecord -> stringResource(R.string.journey_record)
            else -> null
        },
        tag = stringResource(R.string.journey_days, streakDays),
        recordAbove = journey.recordAbove?.let { stringResource(R.string.journey_record_above, it) },
    )
    val density = LocalDensity.current.density
    // The picture keeps its size with a large font, so what is written in it does too.
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
        val measurer = rememberTextMeasurer()
        Box(modifier) {
            Canvas(Modifier.width(PATH_WIDTH.dp).fillMaxHeight()) {
                drawJourney(journey, texts, measurer, style, colors, extra)
            }
            Box(Modifier.align(Alignment.BottomStart).size(PATH_WIDTH.dp, PATH_HEIGHT.dp)) {
                val seat = owlSeat(journey)
                OwlPicture(owl, Modifier.offset(seat.x.dp, seat.y.dp - OWL_HEIGHT).height(OWL_HEIGHT))
            }
        }
    }
}
