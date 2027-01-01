package app.hibou.tracker.ui.addiction

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import app.hibou.tracker.R
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.AddictionPreset

@Composable
internal fun addictionName(addiction: Addiction): String =
    addiction.shownName(LocalConfiguration.current.locales[0].language)

/** [color] counts only for a custom addiction. The standard owl without it, and without any addiction. */
@DrawableRes
internal fun addictionOwl(preset: AddictionPreset?, color: PaletteColor?) = when (preset) {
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
    null -> when (color) {
        PaletteColor.RED -> R.drawable.owl_red
        PaletteColor.ORANGE -> R.drawable.owl_orange
        PaletteColor.YELLOW -> R.drawable.owl_yellow
        PaletteColor.GREEN -> R.drawable.owl_green
        PaletteColor.TEAL -> R.drawable.owl_teal
        PaletteColor.BLUE -> R.drawable.owl_blue
        PaletteColor.PURPLE -> R.drawable.owl_purple
        PaletteColor.PINK -> R.drawable.owl_pink
        null -> R.drawable.owl
    }
}

/** The body and the dark edge of that owl, as in its drawable. */
internal fun owlBody(preset: AddictionPreset?, color: PaletteColor?, dark: Boolean): Pair<Color, Color> =
    when (color.takeIf { preset == null }) {
        PaletteColor.RED -> Color(0xFFBF5446) to Color(0xFF7C3930)
        PaletteColor.ORANGE -> Color(0xFFBD7130) to Color(0xFF7A4B22)
        PaletteColor.YELLOW -> Color(0xFF9E8219) to Color(0xFF675514)
        PaletteColor.GREEN -> Color(0xFF4F8A5C) to Color(0xFF365A3D)
        PaletteColor.TEAL -> Color(0xFF2E8680) to Color(0xFF225854)
        PaletteColor.BLUE -> Color(0xFF4B74A8) to Color(0xFF344C6C)
        PaletteColor.PURPLE -> Color(0xFF85629F) to Color(0xFF584167)
        PaletteColor.PINK -> Color(0xFFB95779) to Color(0xFF783A4F)
        null -> if (dark) Color(0xFFB97E5A) to Color(0xFF7A4D35) else Color(0xFFA8704F) to Color(0xFF6E4530)
    }
