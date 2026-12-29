package app.hibou.tracker.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

// Compose itself finishes these at once when the system animations are turned off.

internal class Motion(private val slide: FiniteAnimationSpec<IntOffset>) {
    fun enter() = slideInHorizontally(slide) { it }

    fun exit() = slideOutHorizontally(slide) { -it / PARALLAX }

    fun popEnter() = slideInHorizontally(slide) { -it / PARALLAX }

    fun popExit() = slideOutHorizontally(slide) { it }
}

private const val PARALLAX = 3
internal const val SCREEN_STIFFNESS = 700f

internal val SpringMotion =
    Motion(spring(Spring.DampingRatioNoBouncy, SCREEN_STIFFNESS, IntOffset.VisibilityThreshold))

/** Linear, so that a screen dragged by the back gesture stays under the finger. */
internal val BackGestureMotion = Motion(tween(250, easing = LinearEasing))
