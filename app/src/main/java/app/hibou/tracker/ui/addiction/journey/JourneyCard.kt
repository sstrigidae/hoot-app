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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Animation
import app.hibou.tracker.domain.addiction.Shown
import app.hibou.tracker.domain.addiction.journey
import app.hibou.tracker.domain.addiction.journeyToPlay
import app.hibou.tracker.ui.common.Eyes
import app.hibou.tracker.ui.common.OWL_HEIGHT
import app.hibou.tracker.ui.common.Owl
import app.hibou.tracker.ui.common.OwlPicture
import app.hibou.tracker.ui.sport.figure.animationsOn
import app.hibou.tracker.ui.theme.LocalExtraColors
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The owl on its journey, as high as [modifier] makes it: at least the path, which stays at the bottom. Only
 * decoration: the streak and the record are said by the numbers next to it.
 *
 * A mark reached since the last show is played once, while [resting] and the app is in front. [load] and [save]
 * keep what has been shown; [shown] is the same as far as the screen knows it already.
 */
@Composable
internal fun JourneyCard(
    addictionId: Long,
    periodStart: Instant,
    streak: Duration,
    record: Duration?,
    @DrawableRes owl: Int,
    /** The body and the dark edge of the owl, for its wings. */
    body: Pair<Color, Color>,
    resting: Boolean,
    shown: Shown?,
    load: suspend () -> Shown?,
    save: suspend (Shown) -> Unit,
    modifier: Modifier = Modifier,
) {
    val streakDays = streak.toMillis() / Duration.ofDays(1).toMillis().toDouble()
    val journey = journey(streakDays, record)
    val reached = journey.reached
    val animations = animationsOn()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    // Null until it is known what to play. The owl is hidden till then only if there is something to play, so
    // that it does not show up where it is going to.
    val next = journeyToPlay(shown, periodStart, reached).first
    val pending = animations && next != null
    var playing by remember(addictionId, periodStart, reached) { mutableStateOf<Playing?>(null) }
    var hopping by remember(addictionId, periodStart, reached) { mutableStateOf(false) }

    LaunchedEffect(addictionId, periodStart, reached, resting, animations) {
        val stored = load()
        val (animation, now) = journeyToPlay(stored, periodStart, reached)
        // The first platform of space has nothing under it in the scene to come from.
        val fromNowhere = reachedPlatform(journey) == 0 && (animation == Animation.MOON || animation == Animation.PLANET)
        val moves = animation?.takeIf { animations && !fromNowhere }
        val frames = moves?.let(::frames).orEmpty()
        val fromBottom = animation == Animation.BRANCH && stored?.periodStart != now.periodStart
        playing = Playing(frames.firstOrNull(), fromBottom)
        if (!resting) return@LaunchedEffect
        lifecycle.withResumed {}
        // Before the first frame, so that leaving in the middle does not play it again.
        if (now != stored) save(now)
        // On the main thread's own timer, like the moves of the other owls.
        withContext(Dispatchers.Main) {
            for (frame in frames) {
                playing = Playing(frame, fromBottom)
                delay(frame.millis)
            }
        }
        playing = Playing(null, fromBottom)
    }

    val frame = playing?.frame ?: TAP.takeIf { hopping }
    val scene = if (frame?.before == true) sceneBefore(journey, streakDays, record) else journey
    val colors = MaterialTheme.colorScheme
    val extra = LocalExtraColors.current
    val style = MaterialTheme.typography.bodySmall
    val texts = SceneTexts(
        top = stringResource(R.string.journey_days, scene.top),
        record = when {
            scene.newRecord -> stringResource(R.string.journey_new_record)
            scene.topIsRecord -> stringResource(R.string.journey_record)
            else -> null
        },
        tag = stringResource(R.string.journey_days, streak.toDays()),
        recordAbove = scene.recordAbove?.let { stringResource(R.string.journey_record_above, it) },
    )
    val stars = frame?.sparkle?.let { sparkleStars(it, frameSeat(frame, scene, fromBottom = false)) }.orEmpty()
    val density = LocalDensity.current.density
    // The picture keeps its size with a large font, so what is written in it does too.
    CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 1f)) {
        val measurer = rememberTextMeasurer()
        Box(modifier) {
            Canvas(Modifier.width(PATH_WIDTH.dp).fillMaxHeight()) {
                drawJourney(scene, texts, measurer, style, colors, extra, stars)
            }
            Box(Modifier.align(Alignment.BottomStart).size(PATH_WIDTH.dp, PATH_HEIGHT.dp)) {
                if (playing == null && pending) return@Box
                val seat = if (frame == null) owlSeat(scene) else frameSeat(frame, scene, playing?.fromBottom == true)
                val place = Modifier.offset(seat.x.dp, seat.y.dp - OWL_HEIGHT)
                if (frame == null) {
                    Owl(owl, place, height = OWL_HEIGHT) {
                        if (animations) {
                            hopping = true
                            scope.launch(Dispatchers.Main) {
                                delay(TAP.millis)
                                hopping = false
                            }
                        }
                    }
                } else {
                    // Still, so no blinking or moving of the thing, and taps do nothing.
                    OwlPicture(
                        owl,
                        place.height(OWL_HEIGHT),
                        eyes = if (frame.pose == Pose.SIT) Eyes.AHEAD else Eyes.CLOSED,
                        wings = body.takeIf { frame.pose == Pose.FLY },
                    )
                }
            }
        }
    }
}

/** The frame being shown, null when the owl is on its own. */
private data class Playing(val frame: Frame?, val fromBottom: Boolean)
