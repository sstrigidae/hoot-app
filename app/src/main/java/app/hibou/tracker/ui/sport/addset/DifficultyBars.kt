package app.hibou.tracker.ui.sport.addset

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.ui.theme.LocalExtraColors

private const val BARS = 4

/** From 1 to 4. With weights the level is about the technique, not about how hard the exercise is. */
internal val Exercise.difficulty: Int?
    get() = level.takeIf { type != ExerciseType.WEIGHT_REPS }

@get:StringRes
internal val Int.difficultyName: Int
    get() = when (this) {
        1 -> R.string.difficulty_easy
        2 -> R.string.difficulty_medium
        3 -> R.string.difficulty_hard
        else -> R.string.difficulty_extreme
    }

/** Like the signal bars of a phone: [difficulty] of the four are filled, in the colour of the level. */
@Composable
internal fun DifficultyBars(difficulty: Int, modifier: Modifier = Modifier) {
    val filled = LocalExtraColors.current.difficulty[difficulty - 1]
    val empty = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    Spacer(
        modifier.size(22.dp, 16.dp).drawBehind {
            val width = 4.dp.toPx()
            val step = (size.width - width) / (BARS - 1)
            repeat(BARS) { bar ->
                val height = size.height * (bar + 1.5f) / (BARS + 0.5f)
                drawRoundRect(
                    if (bar < difficulty) filled else empty,
                    topLeft = Offset(bar * step, size.height - height),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                )
            }
        },
    )
}
