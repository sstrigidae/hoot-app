package app.hibou.tracker.ui.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.hibou.tracker.R
import app.hibou.tracker.ui.sport.figure.animationsOn
import kotlin.random.Random
import kotlin.random.nextLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
        R.drawable.owl_gambling -> after(
            6_000L..12_000L,
            R.drawable.owl_gambling_1 to 110,
            R.drawable.owl_gambling_2 to 130,
            R.drawable.owl_gambling_3 to 110,
            R.drawable.owl_gambling_4 to 180,
        )
        R.drawable.owl_social -> after(
            5_000L..10_000L,
            R.drawable.owl_social_1 to 140,
            owl to 200,
            R.drawable.owl_social_1 to 140,
            owl to 200,
            R.drawable.owl_social_2 to 220,
            R.drawable.owl_social_3 to 260,
        )
        R.drawable.owl_smoking -> after(
            6_000L..12_000L,
            R.drawable.owl_smoking_1 to 130,
            owl to 130,
            R.drawable.owl_smoking_1 to 130,
            R.drawable.owl_smoking_2 to 300,
            R.drawable.owl_smoking_3 to 260,
            R.drawable.owl_smoking_4 to 260,
            R.drawable.owl_smoking_2 to 200,
        )
        else -> null
    }
}

private val BLINK = listOf(Eyes.CLOSED to 140L)

/**
 * An owl that moves its eyes, and some owls the thing they have, now and then and apart from each other.
 * A tap makes it move the thing at once, or blink if it has none that moves.
 */
@Composable
internal fun Owl(
    @DrawableRes owl: Int,
    modifier: Modifier = Modifier,
    /** Of the picture; the [modifier] is of the area that can be tapped, which may be larger. */
    height: Dp = Dp.Unspecified,
    /** What a tap does instead of moving the thing or blinking. */
    onTap: (() -> Unit)? = null,
) {
    // Without a buffer a tap counts only while somebody waits for one, so taps never pile up.
    val blinks = remember { Channel<Unit>() }
    val bursts = remember { Channel<Unit>() }
    val eyes = moving(
        Eyes.AHEAD,
        ::nextEyeMoves,
        blinks,
        listens = { _, eyes -> eyes != Eyes.CLOSED },
        answer = { BLINK },
    )
    val picture = moving(
        owl,
        { nextPropMoves(owl, it) },
        bursts,
        // Only during the pause, which is the first move.
        listens = { index, _ -> index == 0 },
        answer = { moves -> moves.drop(1) },
    )
    val tapped by rememberUpdatedState(onTap)
    Box(
        // Not clickable: the owl stays decoration for a screen reader, and shows no ripple.
        modifier.pointerInput(owl) {
            val taps = if (nextPropMoves(owl, Random) == null) blinks else bursts
            detectTapGestures { tapped?.invoke() ?: run { taps.trySend(Unit) } }
        },
        contentAlignment = Alignment.Center,
    ) {
        OwlPicture(picture, Modifier.height(height), eyes)
    }
}

/**
 * The frame to show now: [rest], or one of the [nextMoves] while the app is in front and animations are on.
 * A tap from [taps] during a move that [listens] plays the [answer] instead of what is left.
 */
@Composable
private fun <T> moving(
    rest: T,
    nextMoves: (Random) -> List<Pair<T, Long>>?,
    taps: ReceiveChannel<Unit>,
    listens: (Int, T) -> Boolean,
    answer: (List<Pair<T, Long>>) -> List<Pair<T, Long>>,
): T {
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
                        val moves = nextMoves(Random) ?: break
                        for ((index, move) in moves.withIndex()) {
                            val (next, millis) = move
                            frame = next
                            if (!listens(index, next)) {
                                delay(millis)
                            } else if (withTimeoutOrNull(millis) { taps.receive() } != null) {
                                for ((shown, time) in answer(moves)) {
                                    frame = shown
                                    delay(time)
                                }
                                break
                            }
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
internal fun OwlPicture(
    @DrawableRes picture: Int,
    modifier: Modifier = Modifier,
    eyes: Eyes = Eyes.AHEAD,
    /** The body and the dark edge of the owl, to spread its wings; null to keep them folded. */
    wings: Pair<Color, Color>? = null,
) {
    Image(
        painterResource(picture),
        contentDescription = null,
        modifier = modifier.drawWithContent {
            drawContent()
            drawEyes(eyes)
            wings?.let { (body, edge) -> drawWings(body, edge) }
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
        // Larger than the picture, to be easier to hit.
        Owl(owl, Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp), height = OWL_HEIGHT)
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

/** Seven pixels on each side of the body, partly out of the picture (design A9.1). */
private fun DrawScope.drawWings(body: Color, edge: Color) {
    val pixel = size.height / 13
    fun pixels(x: Int, y: Int, width: Int, color: Color) =
        drawRect(color, Offset(x * pixel, y * pixel), Size(width * pixel, pixel))
    // Each row in one piece, so no seams show between its pixels.
    for ((x, y, width) in WING) {
        // The right one mirrors the left one, over a body of 14 pixels.
        pixels(x, y, width, body)
        pixels(14 - x - width, y, width, body)
    }
    // The dark tips, over the lowest row.
    pixels(-3, 8, 1, edge)
    pixels(16, 8, 1, edge)
}

/** The rows of the left wing: the first pixel from the left edge of the body, the row and the length. */
private val WING = listOf(Triple(-2, 6, 2), Triple(-3, 7, 3), Triple(-3, 8, 2))

private val Pupil = Color(0xFF0E0C0B)
private val Glint = Color(0xFFF2EDEC)
