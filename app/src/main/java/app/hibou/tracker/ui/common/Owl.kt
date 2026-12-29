package app.hibou.tracker.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

/** The app's owl, which moves its eyes now and then; only decoration, so a screen reader skips it. */
@Composable
internal fun Owl(modifier: Modifier = Modifier) {
    var eyes by remember { mutableStateOf(Eyes.AHEAD) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val animations = animationsOn()
    LaunchedEffect(lifecycle, animations) {
        if (!animations) return@LaunchedEffect
        // It sleeps between the moves, so a still owl costs no frames.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // On the main thread's own timer: the dispatcher of Compose has none.
            withContext(Dispatchers.Main) {
                while (true) {
                    for ((next, millis) in nextEyeMoves(Random)) {
                        eyes = next
                        delay(millis)
                    }
                }
            }
        }
    }
    Image(
        painterResource(R.drawable.owl),
        contentDescription = null,
        modifier = modifier.drawWithContent {
            drawContent()
            drawEyes(eyes)
        },
    )
}

/** The title of a tab with the owl before it. The text needs a start padding of 8 dp. */
@Composable
internal fun OwlTitle(text: @Composable () -> Unit) {
    // TopAppBar insets a title by 16 dp; the text edge of the screens is 20 dp.
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // A pixel of the picture is 2 dp here.
        Owl(Modifier.size(28.dp, 26.dp))
        text()
    }
}

/** In the pixels of the picture, which is 14 by 13 of them. */
private fun DrawScope.drawEyes(eyes: Eyes) {
    fun pixels(x: Int, y: Int, width: Int, height: Int, color: Color) = drawRect(
        color,
        Offset(x * size.width / 14, y * size.height / 13),
        Size(width * size.width / 14, height * size.height / 13),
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
