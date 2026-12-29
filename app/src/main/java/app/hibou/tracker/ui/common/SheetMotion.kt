// Material 3 1.4 has no public way to change how its panels move: its motion scheme is internal, and it closes
// them in a blink. SheetTest fails if an update of the library takes this away.
@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package app.hibou.tracker.ui.common

import androidx.compose.animation.core.spring
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable

/** Soft springs for a panel: it slides in with hardly any bounce and leaves as calmly. */
private class SheetMotion(base: MotionScheme) : MotionScheme by base {
    // Opening, and settling after a drag.
    override fun <T> defaultSpatialSpec() = spring<T>(dampingRatio = 0.86f, stiffness = 320f)

    // The dimming behind the panel.
    override fun <T> defaultEffectsSpec() = spring<T>(dampingRatio = 1f, stiffness = 320f)

    // Closing.
    override fun <T> fastEffectsSpec() = spring<T>(dampingRatio = 1f, stiffness = 380f)
}

/** Panels in [panel] move softly; what is inside them, wrapped in the given function, moves as everywhere else. */
@Composable
internal fun SoftSheetMotion(panel: @Composable (inside: @Composable (@Composable () -> Unit) -> Unit) -> Unit) {
    val usual = MaterialTheme.motionScheme
    MaterialTheme(motionScheme = SheetMotion(usual)) {
        panel { content -> MaterialTheme(motionScheme = usual, content = content) }
    }
}
