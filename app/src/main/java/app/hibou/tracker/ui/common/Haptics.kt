package app.hibou.tracker.ui.common

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.View

/** One primitive of a vibration, [scale] of its full strength, [delay] ms after the one before it. */
internal class Tick(val primitive: Int, val scale: Float, val delay: Int = 0)

/**
 * The faint vibrations. The app makes them itself, so they stay when the system touch feedback is off.
 * [fallback] is for a phone without the primitives.
 */
enum class Haptic(internal val fallback: Int, internal vararg val ticks: Tick) {
    STEP(VibrationEffect.EFFECT_TICK, Tick(VibrationEffect.Composition.PRIMITIVE_TICK, 0.3f)),
    LIMIT(VibrationEffect.EFFECT_DOUBLE_CLICK, Tick(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f)),
    SET_ADDED(VibrationEffect.EFFECT_CLICK, Tick(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.35f)),
    RECORD(
        VibrationEffect.EFFECT_DOUBLE_CLICK,
        Tick(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.35f),
        Tick(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f, delay = 90),
    ),
}

/** A +/− button that leaves the text as it was is at a limit. */
fun stepHaptic(before: CharSequence, after: CharSequence) =
    if (before.contentEquals(after)) Haptic.LIMIT else Haptic.STEP

fun View.perform(haptic: Haptic) = context.vibrate(haptic)

/** Sent as media: the system switches off touch vibrations together with the touch feedback. */
// Lint cannot see that the primitives in [Haptic] are all Composition constants.
@SuppressLint("WrongConstant")
private fun Context.vibrate(haptic: Haptic) {
    val vibrator = getSystemService(VibratorManager::class.java).defaultVibrator
    val primitives = haptic.ticks.map { it.primitive }.toIntArray()
    val effect = if (vibrator.areAllPrimitivesSupported(*primitives)) {
        VibrationEffect.startComposition()
            .apply { haptic.ticks.forEach { addPrimitive(it.primitive, it.scale, it.delay) } }
            .compose()
    } else {
        VibrationEffect.createPredefined(haptic.fallback)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
    }
}
