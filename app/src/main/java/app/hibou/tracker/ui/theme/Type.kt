package app.hibou.tracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.hibou.tracker.R

// One variable font file, so each weight has to set the weight axis itself.
// SemiBold is drawn at 500, as the real 600 looks too heavy.
private val Onest = FontFamily(
    onestFont(FontWeight.Normal),
    onestFont(FontWeight.SemiBold, drawn = FontWeight.Medium),
)

private fun onestFont(weight: FontWeight, drawn: FontWeight = weight) = Font(
    R.font.onest,
    weight,
    variationSettings = FontVariation.Settings(drawn, FontStyle.Normal),
)

private fun TextStyle.onest() = copy(fontFamily = Onest, fontFeatureSettings = "pnum")

private fun TextStyle.onest(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) =
    onest().copy(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

internal val AppTypography = with(Typography()) {
    Typography(
        displayLarge = displayLarge.onest(),
        displayMedium = displayMedium.onest(),
        displaySmall = displaySmall.onest(),
        headlineLarge = headlineLarge.onest(),
        headlineMedium = headlineMedium.onest(),
        headlineSmall = headlineSmall.onest(),
        titleLarge = titleLarge.onest(20, 26, FontWeight.SemiBold),
        titleMedium = titleMedium.onest(16, 22, FontWeight.SemiBold),
        titleSmall = titleSmall.onest(16, 24),
        bodyLarge = bodyLarge.onest(16, 24),
        bodyMedium = bodyMedium.onest(16, 24),
        bodySmall = bodySmall.onest(13, 18),
        labelLarge = labelLarge.onest(16, 22, FontWeight.SemiBold),
        labelMedium = labelMedium.onest(13, 18),
        labelSmall = labelSmall.onest(13, 18),
    )
}
