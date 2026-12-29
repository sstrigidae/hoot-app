package app.hibou.tracker.ui.sport.addset

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.ui.theme.LocalExtraColors

private val markSize = 46.dp

/** A titled block of rows; the title stays on top while its rows scroll. */
internal fun <T> LazyListScope.group(
    key: String,
    title: String?,
    items: List<T>,
    id: (T) -> String,
    row: @Composable (item: T, shape: RoundedCornerShape) -> Unit,
) {
    if (items.isEmpty()) return
    if (title != null) {
        stickyHeader(key) {
            Text(
                title,
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(start = 8.dp, top = 12.dp, bottom = 4.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
    // The same exercise can be in two groups, so the group is part of the key.
    itemsIndexed(items, key = { _, item -> "$key:${id(item)}" }) { index, item ->
        val top = if (index == 0) 24.dp else 8.dp
        val bottom = if (index == items.lastIndex) 24.dp else 8.dp
        row(item, RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
    }
}

@Composable
internal fun ExerciseRow(
    name: AnnotatedString,
    value: String?,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    otherName: AnnotatedString? = null,
    difficulty: Int? = null,
    mark: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        Row(
            // Inside the surface, so the ripple follows its shape. The design has no vibration.
            modifier = Modifier
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(R.string.show_muscles),
                    onLongClick = onLongClick,
                    hapticFeedbackEnabled = false,
                    onClick = onClick,
                )
                .heightIn(min = 64.dp).padding(start = 10.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            mark()
            // The value and the bars go under the name when a large font leaves no room beside it.
            val nameWidth = 150.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            FlowRow(Modifier.weight(1f), itemVerticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).widthIn(min = nameWidth).padding(end = 8.dp)) {
                    Text(name)
                    if (otherName != null) {
                        Text(otherName, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (value != null) {
                        Text(
                            value,
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (difficulty != null) {
                        val description =
                            stringResource(R.string.difficulty, stringResource(difficulty.difficultyName))
                        DifficultyBars(difficulty, Modifier.semantics { contentDescription = description })
                    }
                }
            }
        }
    }
}

internal fun underlined(text: String, ranges: List<IntRange>) = buildAnnotatedString {
    append(text)
    val style = SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Bold)
    ranges.forEach { addStyle(style, it.first, it.last + 1) }
}

@get:StringRes
internal val ExerciseType.label: Int
    get() = when (this) {
        ExerciseType.WEIGHT_REPS -> R.string.type_weight
        ExerciseType.BODYWEIGHT_REPS -> R.string.type_bodyweight
        ExerciseType.HOLD -> R.string.type_hold
    }

@get:DrawableRes
private val ExerciseType.icon: Int
    get() = when (this) {
        ExerciseType.WEIGHT_REPS -> R.drawable.ic_type_weight
        ExerciseType.BODYWEIGHT_REPS -> R.drawable.ic_type_bodyweight
        ExerciseType.HOLD -> R.drawable.ic_type_hold
    }

/** The types differ by icon, shape and fill. */
@Composable
internal fun TypeMark(exercise: Exercise) {
    val colors = MaterialTheme.colorScheme
    val (modifier, tint) = when (exercise.type) {
        ExerciseType.WEIGHT_REPS ->
            Modifier.background(colors.secondaryContainer, RoundedCornerShape(14.dp)) to colors.onSecondaryContainer
        ExerciseType.BODYWEIGHT_REPS ->
            Modifier.background(colors.onSurface, CircleShape) to colors.surfaceContainer
        ExerciseType.HOLD ->
            Modifier.border(3.dp, LocalExtraColors.current.progress, CircleShape) to colors.onSurface
    }
    Box(Modifier.size(markSize).then(modifier), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(exercise.type.icon),
            stringResource(exercise.type.label),
            Modifier.size(28.dp),
            tint = tint,
        )
    }
}
