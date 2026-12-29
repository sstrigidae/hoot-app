package app.hibou.tracker.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry

// Compose itself finishes these at once when the system animations are turned off.

private typealias Scope = AnimatedContentTransitionScope<NavBackStackEntry>

internal class Motion(
    private val slide: FiniteAnimationSpec<IntOffset>,
    private val fade: FiniteAnimationSpec<Float>,
) {
    fun enter(scope: Scope): EnterTransition = scope.tabStep().let { step ->
        if (step == 0) slideInHorizontally(slide) { it }
        else slideInHorizontally(slide) { step * it / TAB_SHIFT } + fadeIn(fade)
    }

    fun exit(scope: Scope): ExitTransition = scope.tabStep().let { step ->
        if (step == 0) slideOutHorizontally(slide) { -it / PARALLAX }
        else slideOutHorizontally(slide) { -step * it / TAB_SHIFT } + fadeOut(fade)
    }

    fun popEnter(scope: Scope): EnterTransition = scope.tabStep().let { step ->
        if (step == 0) slideInHorizontally(slide) { -it / PARALLAX }
        else slideInHorizontally(slide) { step * it / TAB_SHIFT } + fadeIn(fade)
    }

    fun popExit(scope: Scope): ExitTransition = scope.tabStep().let { step ->
        if (step == 0) slideOutHorizontally(slide) { it }
        else slideOutHorizontally(slide) { -step * it / TAB_SHIFT } + fadeOut(fade)
    }

    private fun Scope.tabStep() = tabStep(initialState.destination.route, targetState.destination.route)
}

private const val PARALLAX = 3
private const val TAB_SHIFT = 5
private const val STIFFNESS = 700f

internal val SpringMotion = Motion(
    slide = spring(Spring.DampingRatioNoBouncy, STIFFNESS, IntOffset.VisibilityThreshold),
    fade = spring(Spring.DampingRatioNoBouncy, STIFFNESS),
)

/** Linear, so that a screen dragged by the back gesture stays under the finger. */
internal val BackGestureMotion = Motion(
    slide = tween(250, easing = LinearEasing),
    fade = tween(250, easing = LinearEasing),
)

/** 1 for a move to a tab on the right, -1 to the left, 0 when it is not a move between tabs. */
internal fun tabStep(from: String?, to: String?): Int {
    val start = Tab.entries.find { it.route == from } ?: return 0
    val end = Tab.entries.find { it.route == to } ?: return 0
    return end.compareTo(start).coerceIn(-1, 1)
}
