package app.hibou.tracker.ui.addiction

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.Trigger

@Composable
internal fun triggerLabel(trigger: Trigger): String =
    trigger.name ?: trigger.builtin!!.name(LocalConfiguration.current.locales[0].language)

/** The names of the starting triggers in the language on the screen. */
@Composable
internal fun builtinTriggerNames(): Map<BuiltinTrigger, String> {
    val language = LocalConfiguration.current.locales[0].language
    return BuiltinTrigger.entries.associateWith { it.name(language) }
}

/** The names of the starting triggers in both languages of the app. */
internal fun allBuiltinTriggerNames(): Map<BuiltinTrigger, List<String>> =
    BuiltinTrigger.entries.associateWith { listOf(it.nameUk, it.nameEn) }
