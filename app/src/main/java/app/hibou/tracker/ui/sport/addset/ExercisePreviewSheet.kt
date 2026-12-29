package app.hibou.tracker.ui.sport.addset

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hibou.tracker.App
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.zonesByLevel
import app.hibou.tracker.ui.common.AppSheet
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.sport.BodyFigures
import app.hibou.tracker.ui.sport.figure.CloseUps
import app.hibou.tracker.ui.sport.figure.ExerciseFigure
import app.hibou.tracker.ui.sport.figure.Figures
import app.hibou.tracker.ui.sport.figure.GripAndStance
import app.hibou.tracker.ui.sport.figure.MuscleCloseUp
import app.hibou.tracker.ui.sport.figure.animationsOn
import app.hibou.tracker.ui.sport.figure.figurePalette
import app.hibou.tracker.ui.sport.names
import app.hibou.tracker.ui.theme.LocalExtraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@get:StringRes
private val Involvement.label: Int
    get() = when (this) {
        Involvement.PRIMARY -> R.string.level_primary
        Involvement.SECONDARY -> R.string.level_secondary
        Involvement.MINOR -> R.string.level_minor
    }

/** The colour of a level of involvement; it does not depend on the sets done. */
internal fun levelColor(level: Involvement, low: Color, high: Color) = when (level) {
    Involvement.PRIMARY -> high
    Involvement.SECONDARY -> lerp(low, high, 0.5f)
    Involvement.MINOR -> low
}

private val FIGURE_HEIGHT = 400.dp

/** A panel that shows how an exercise is done and which muscles it works. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExercisePreviewSheet(exercise: Exercise, language: String, onClose: () -> Unit) {
    val colors = LocalExtraColors.current
    val container = (LocalContext.current.applicationContext as App).container
    val read by produceState<Pair<Figures, CloseUps>?>(null) {
        value = withContext(Dispatchers.IO) { container.figures to container.closeUps }
    }
    // Opened only with everything in it: what appears while it slides in would make it stutter.
    val (figures, closeUps) = read ?: return
    val figure = figures.exercises[exercise.id] // custom exercises have none
    val animations = animationsOn()
    var playing by rememberSaveable(exercise.id) { mutableStateOf(animations) }
    val palette = figurePalette(MaterialTheme.colorScheme.surfaceContainer)
    val color = { level: Involvement ->
        // The list under the figure uses the figure's own colours.
        if (figure == null) levelColor(level, colors.heatLow, colors.heatHigh) else Color(palette.level(level))
    }

    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    AppSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        ) {
            // With a large font the button goes under the name, so the name keeps the whole width.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.widthIn(min = 210.dp).weight(1f)) {
                    NameWithSubtitle(
                        AnnotatedString(exercise.name(language)),
                        exercise.englishSubtitle(language)?.let(::AnnotatedString),
                        nameModifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    exercise.level?.let { level ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(
                                    if (exercise.difficulty == null) R.string.technique else R.string.difficulty,
                                    stringResource(level.difficultyName),
                                ),
                                Modifier.weight(1f, fill = false),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 16.sp,
                            )
                            exercise.difficulty?.let { DifficultyBars(it) }
                        }
                    }
                }
                if (figure != null) {
                    FilledTonalButton(onClick = { playing = !playing }) {
                        Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play), null)
                        Text(
                            stringResource(if (playing) R.string.pause_animation else R.string.play_animation),
                            Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            val place = Modifier.fillMaxWidth().height(FIGURE_HEIGHT).padding(vertical = 16.dp)
            if (figure != null) {
                ExerciseFigure(
                    figures,
                    figure,
                    exercise.zones,
                    palette,
                    stringResource(R.string.figure_description, exercise.name(language)),
                    language,
                    // Still while the panel slides in, so the slide has the frames to itself.
                    playing && sheet.currentValue == SheetValue.Expanded,
                    place,
                )
            } else {
                BodyFigures(place) { zone -> exercise.zones[zone]?.let(color) ?: colors.zoneIdle }
            }
            exercise.zonesByLevel().forEach { (level, zones) ->
                Row(
                    modifier = Modifier.padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(14.dp).background(color(level), CircleShape))
                    Text(
                        stringResource(level.label),
                        Modifier.widthIn(min = 104.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 16.sp,
                    )
                    Text(names(zones), Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (figure != null) {
                val drawings = closeUps.exercises[exercise.id]
                listOfNotNull(drawings?.hands, drawings?.feet).forEach {
                    GripAndStance(closeUps, it, language, Modifier.padding(top = 16.dp))
                }
                MuscleCloseUp(figures.anatomy, figure.detail, language, Modifier.padding(top = 16.dp))
            }
        }
    }
}
