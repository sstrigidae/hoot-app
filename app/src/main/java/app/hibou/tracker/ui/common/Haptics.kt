package app.hibou.tracker.ui.common

import android.view.HapticFeedbackConstants
import android.view.View

/** The faint vibrations. All exist since Android 11 and follow the system touch feedback setting. */
enum class Haptic(val constant: Int) {
    STEP(HapticFeedbackConstants.CLOCK_TICK),
    LIMIT(HapticFeedbackConstants.REJECT),
    SET_ADDED(HapticFeedbackConstants.CONFIRM),
    RECORD(HapticFeedbackConstants.LONG_PRESS),
}

/** A +/− button that leaves the text as it was is at a limit. */
fun stepHaptic(before: CharSequence, after: CharSequence) =
    if (before.contentEquals(after)) Haptic.LIMIT else Haptic.STEP

fun View.perform(haptic: Haptic) {
    performHapticFeedback(haptic.constant)
}
