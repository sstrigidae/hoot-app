package app.hibou.tracker.ui.addiction

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.AddictionPreset

@Composable
internal fun addictionName(addiction: Addiction): String =
    addiction.shownName(LocalConfiguration.current.locales[0].language)

/** The standard owl for a custom addiction, and without any. */
@DrawableRes
internal fun addictionOwl(preset: AddictionPreset?) = when (preset) {
    AddictionPreset.ALCOHOL -> R.drawable.owl_alcohol
    AddictionPreset.SMOKING -> R.drawable.owl_smoking
    AddictionPreset.VAPING -> R.drawable.owl_vaping
    AddictionPreset.PORN -> R.drawable.owl_porn
    AddictionPreset.GAMBLING -> R.drawable.owl_gambling
    AddictionPreset.SOCIAL -> R.drawable.owl_social
    AddictionPreset.GAMES -> R.drawable.owl_games
    AddictionPreset.SWEETS -> R.drawable.owl_sweets
    AddictionPreset.FASTFOOD -> R.drawable.owl_fastfood
    AddictionPreset.CAFFEINE -> R.drawable.owl_caffeine
    AddictionPreset.SHOPPING -> R.drawable.owl_shopping
    AddictionPreset.CANNABIS -> R.drawable.owl_cannabis
    null -> R.drawable.owl
}
