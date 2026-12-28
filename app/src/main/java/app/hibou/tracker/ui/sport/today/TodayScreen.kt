package app.hibou.tracker.ui.sport.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.ui.sport.addset.EditSetSheet
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.UndoDelete
import app.hibou.tracker.ui.sport.setValue
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    /** Height of the floating bar that covers the bottom of the screen. */
    bottomBar: Dp,
    onExercise: (String) -> Unit,
    actions: @Composable () -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
    editViewModel: EditSetViewModel = viewModel(factory = EditSetViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    Column(Modifier.fillMaxSize()) {
        val minutes = data?.takeIf { it.workouts.isNotEmpty() }?.minutes
        TopAppBar(
            title = {
                Text(
                    if (minutes == null) {
                        stringResource(R.string.today)
                    } else {
                        stringResource(R.string.minutes_value, minutes)
                    },
                    // TopAppBar insets a title by 16 dp; the text edge is 20 dp.
                    Modifier.padding(start = 4.dp),
                )
            },
            actions = { actions() },
        )
        Box(Modifier.weight(1f)) {
            data?.let { SetList(it, locale, bottomBar, onExercise, onSet = { set -> editedId = set.id }) }
            val background = MaterialTheme.colorScheme.background
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomBar + 24.dp)
                    .background(Brush.verticalGradient(0f to background.copy(alpha = 0f), 0.65f to background)),
            )
            UndoDelete(editViewModel, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBar))
        }
    }

    data?.workouts?.flatMap { it.exercises }?.forEach { group ->
        group.sets.find { it.id == editedId }?.let { set ->
            EditSetSheet(group.exercise, set, editViewModel, onClose = { editedId = null })
        }
    }
}

// No item keys: with them a new exercise on top would appear above the visible part of the list.
@Composable
private fun SetList(
    today: Today,
    locale: Locale,
    bottomBar: Dp,
    onExercise: (String) -> Unit,
    onSet: (WorkoutSet) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = bottomBar + 12.dp),
    ) {
        if (!today.hasAnySets) {
            item {
                Text(
                    stringResource(R.string.add_first_set),
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        today.workouts.forEach { workout ->
            if (today.workouts.size > 1) {
                item {
                    val duration = stringResource(R.string.minutes_value, workout.minutes)
                    Text(
                        stringResource(R.string.workout_row, workout.number, duration),
                        Modifier
                            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
                            .semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(workout.exercises.size) { index ->
                ExerciseRow(
                    workout.exercises[index],
                    locale,
                    first = index == 0,
                    last = index == workout.exercises.lastIndex,
                    onExercise,
                    onSet,
                )
            }
        }
    }
}

@Composable
private fun ExerciseRow(
    group: TodayExercise,
    locale: Locale,
    first: Boolean,
    last: Boolean,
    onExercise: (String) -> Unit,
    onSet: (WorkoutSet) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val top = if (first) 24.dp else 8.dp
    val bottom = if (last) 24.dp else 8.dp
    val seconds = stringResource(R.string.seconds_value)
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = if (last) 0.dp else 3.dp),
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = colors.surfaceContainer,
        contentColor = colors.onSurface,
    ) {
        FlowRow(
            modifier = Modifier
                .heightIn(min = 64.dp)
                .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 128.dp)
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { onExercise(group.exercise.id) },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(group.exercise.name(locale.language))
            }
            group.sets.forEach { set ->
                Box(
                    modifier = Modifier
                        .widthIn(min = 48.dp)
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { onSet(set) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        setValue(group.exercise.type, set, locale, seconds),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
