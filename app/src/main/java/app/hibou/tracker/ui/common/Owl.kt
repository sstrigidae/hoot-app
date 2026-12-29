package app.hibou.tracker.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.hibou.tracker.R
import app.hibou.tracker.ui.sport.figure.animationsOn
import kotlin.random.Random
import kotlin.random.nextLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal enum class Eyes { AHEAD, LEFT, RIGHT, CLOSED }

/** A pause of several seconds, then a blink or a look aside. Each frame has its time in milliseconds. */
internal fun nextEyeMoves(random: Random): List<Pair<Eyes, Long>> {
    val pause = Eyes.AHEAD to random.nextLong(3_000, 9_000)
    val aside = random.nextLong(500, 1_100)
    return when (random.nextInt(5)) {
        0, 1 -> listOf(pause, Eyes.CLOSED to 140)
        2 -> listOf(pause, Eyes.LEFT to aside)
        3 -> listOf(pause, Eyes.RIGHT to aside)
        else -> listOf(pause, Eyes.LEFT to aside, Eyes.RIGHT to aside)
    }
}

/**
 * What an owl does with the thing it has: a pause of several seconds, then its frames, like [nextEyeMoves].
 * Null for an owl whose thing stays still.
 */
internal fun nextPropMoves(@DrawableRes owl: Int, random: Random): List<Pair<Int, Long>>? {
    fun after(pause: LongRange, vararg frames: Pair<Int, Long>) = listOf(owl to random.nextLong(pause)) + frames
    return when (owl) {
        R.drawable.owl_caffeine -> after(
            4_000L..9_000L,
            R.drawable.owl_caffeine_1 to 220,
            R.drawable.owl_caffeine_2 to 220,
            R.drawable.owl_caffeine_3 to 220,
            owl to 220,
            R.drawable.owl_caffeine_1 to 220,
            R.drawable.owl_caffeine_2 to 220,
            R.drawable.owl_caffeine_3 to 220,
        )
        R.drawable.owl_vaping -> after(
            6_000L..12_000L,
            R.drawable.owl_vaping_1 to 220,
            R.drawable.owl_vaping_2 to 220,
            R.drawable.owl_vaping_3 to 500,
            R.drawable.owl_vaping_4 to 160,
            R.drawable.owl_vaping_5 to 180,
        )
        R.drawable.owl_sport -> after(
            5_000L..10_000L,
            R.drawable.owl_sport_1 to 140,
            R.drawable.owl_sport_2 to 450,
            R.drawable.owl_sport_1 to 140,
            owl to 300,
            R.drawable.owl_sport_1 to 140,
            R.drawable.owl_sport_2 to 450,
            R.drawable.owl_sport_1 to 140,
        )
        else -> null
    }
}

/** An owl that moves its eyes, and some owls the thing they have, now and then and apart from each other. */
@Composable
internal fun Owl(@DrawableRes owl: Int, modifier: Modifier = Modifier) {
    val eyes = moving(Eyes.AHEAD, ::nextEyeMoves)
    val picture = moving(owl) { nextPropMoves(owl, it) }
    OwlPicture(picture, modifier, eyes)
}

/** The frame to show now: [rest], or one of the [nextMoves] while the app is in front and animations are on. */
@Composable
private fun <T> moving(rest: T, nextMoves: (Random) -> List<Pair<T, Long>>?): T {
    var frame by remember(rest) { mutableStateOf(rest) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val animations = animationsOn()
    LaunchedEffect(lifecycle, animations, rest) {
        if (!animations) return@LaunchedEffect
        // It sleeps between the moves, so a still owl costs no frames.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // On the main thread's own timer: the dispatcher of Compose has none.
            withContext(Dispatchers.Main) {
                try {
                    while (true) {
                        for ((next, millis) in nextMoves(Random) ?: break) {
                            frame = next
                            delay(millis)
                        }
                    }
                } finally {
                    frame = rest
                }
            }
        }
    }
    return frame
}

/** One of the owls, still. Only decoration, so a screen reader skips it. */
@Composable
internal fun OwlPicture(@DrawableRes picture: Int, modifier: Modifier = Modifier, eyes: Eyes = Eyes.AHEAD) {
    Image(
        painterResource(picture),
        contentDescription = null,
        modifier = modifier.drawWithContent {
            drawContent()
            drawEyes(eyes)
        },
    )
}

/** A pixel of a picture is 2 dp then. The width depends on what the owl has with it. */
internal val OWL_HEIGHT = 26.dp

/** The title of a tab with the owl before it. The text needs a start padding of 8 dp. */
@Composable
internal fun OwlTitle(@DrawableRes owl: Int, text: @Composable () -> Unit) {
    // TopAppBar insets a title by 16 dp; the text edge of the screens is 20 dp.
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Owl(owl, Modifier.height(OWL_HEIGHT))
        text()
    }
}

/** In the pixels of the picture. Every owl is 13 of them high and stands at the left. */
private fun DrawScope.drawEyes(eyes: Eyes) {
    val pixel = size.height / 13
    fun pixels(x: Int, y: Int, width: Int, height: Int, color: Color) = drawRect(
        color,
        Offset(x * pixel, y * pixel),
        Size(width * pixel, height * pixel),
    )
    if (eyes == Eyes.CLOSED) {
        pixels(2, 6, 4, 1, Pupil)
        pixels(8, 6, 4, 1, Pupil)
        return
    }
    val aside = when (eyes) {
        Eyes.LEFT -> -1
        Eyes.RIGHT -> 1
        else -> 0
    }
    for (x in listOf(3 + aside, 9 + aside)) {
        pixels(x, 5, 2, 2, Pupil)
        pixels(x, 5, 1, 1, Glint)
    }
}

private val Pupil = Color(0xFF0E0C0B)
private val Glint = Color(0xFFF2EDEC)
