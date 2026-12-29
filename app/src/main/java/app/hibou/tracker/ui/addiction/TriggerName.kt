package app.hibou.tracker.ui.addiction

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.Trigger
import java.util.Locale

@Composable
internal fun triggerLabel(trigger: Trigger): String =
    trigger.name ?: stringResource(triggerName(trigger.builtin!!))

/** The names of the starting triggers in the language on the screen. */
@Composable
internal fun builtinTriggerNames(): Map<BuiltinTrigger, String> =
    BuiltinTrigger.entries.associateWith { stringResource(triggerName(it)) }

/** The names of the starting triggers in both languages of the app. */
@SuppressLint("AppBundleLocaleChanges") // Installed as an APK, which has both languages.
internal fun allBuiltinTriggerNames(context: Context): Map<BuiltinTrigger, List<String>> {
    val translated = listOf("uk", "en").map { language ->
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language))
        context.createConfigurationContext(configuration)
    }
    return BuiltinTrigger.entries.associateWith { trigger -> translated.map { it.getString(triggerName(trigger)) } }
}

@StringRes
internal fun triggerName(trigger: BuiltinTrigger) = when (trigger) {
    BuiltinTrigger.BOREDOM -> R.string.trigger_boredom
    BuiltinTrigger.STRESS -> R.string.trigger_stress
    BuiltinTrigger.LONELINESS -> R.string.trigger_loneliness
    BuiltinTrigger.TIREDNESS -> R.string.trigger_tiredness
    BuiltinTrigger.LATE_IN_BED_WITH_PHONE -> R.string.trigger_late_in_bed_with_phone
    BuiltinTrigger.SOCIAL_MEDIA -> R.string.trigger_social_media
    BuiltinTrigger.ALCOHOL -> R.string.trigger_alcohol
    BuiltinTrigger.SKIPPED_WORKOUT -> R.string.trigger_skipped_workout
    BuiltinTrigger.CONFLICT -> R.string.trigger_conflict
    BuiltinTrigger.REST -> R.string.trigger_rest
    BuiltinTrigger.DESERVED_AFTER_DAYS -> R.string.trigger_deserved_after_days
    BuiltinTrigger.PROCRASTINATION -> R.string.trigger_procrastination
}
