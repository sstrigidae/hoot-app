package app.hibou.tracker.ui.sport.today

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.DEFAULT_PERIOD
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.PERIODS
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.OwlTitle
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.rememberPress
import app.hibou.tracker.ui.common.squish
import app.hibou.tracker.ui.sport.BodyMap
import app.hibou.tracker.ui.sport.addset.EditSetSheet
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.ForgetUndoOnLeave
import app.hibou.tracker.ui.sport.addset.RemoveExerciseSheet
import app.hibou.tracker.ui.sport.addset.UndoDelete
import app.hibou.tracker.ui.sport.calendar.offersUndo
import app.hibou.tracker.ui.sport.setValue
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    /** Height of the floating bar that covers the bottom of the screen. */
    bottomBar: Dp,
    onExercise: (String) -> Unit,
    onDay: (LocalDate) -> Unit,
    onAllWorkouts: () -> Unit,
    actions: @Composable () -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
    editViewModel: EditSetViewModel = viewModel(factory = EditSetViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removedId by rememberSaveable { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    ForgetUndoOnLeave(editViewModel)

    Column(Modifier.fillMaxSize()) {
        val minutes = data?.takeIf { it.workouts.isNotEmpty() }?.minutes
        TopAppBar(
            title = {
                OwlTitle(R.drawable.owl_sport) {
                    Text(
                        if (minutes == null) {
                            stringResource(R.string.today)
                        } else {
                            stringResource(R.string.today_minutes, minutes)
                        },
                        Modifier.padding(start = 8.dp),
                        // With a large font the row has no room for it in full size.
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 8.sp,
                            maxFontSize = LocalTextStyle.current.fontSize,
                        ),
                        softWrap = false,
                        maxLines = 1,
                    )
                }
            },
            actions = { actions() },
        )
        Box(Modifier.weight(1f)) {
            TodayList(
                data,
                locale,
                bottomBar,
                onPeriod = viewModel::selectPeriod,
                onExercise,
                onSet = { set -> editedId = set.id },
                onRemove = { removedId = it },
                onDay = { date ->
                    editViewModel.forget()
                    onDay(date)
                },
                onAllWorkouts = {
                    editViewModel.forget()
                    onAllWorkouts()
                },
            )
            val background = MaterialTheme.colorScheme.background
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomBar + 24.dp)
                    .background(Brush.verticalGradient(0f to background.copy(alpha = 0f), 0.65f to background)),
            )
            UndoDelete(
                editViewModel,
                Modifier.align(Alignment.BottomCenter).padding(bottom = bottomBar),
                // Not for a day opened from here: its undo would flash on the way back.
                offered = offersUndo(editViewModel.deleted, setOfNotNull(data?.past?.date), ZoneId.systemDefault()),
            )
        }
    }

    EditedSet(data?.workouts.orEmpty(), editedId, editViewModel, onClose = { editedId = null })
    RemovedExercise(data?.workouts.orEmpty(), removedId, editViewModel, onClose = { removedId = null })
}

/** The panel that deletes the exercise with [exerciseId] from the day of the [workouts]. */
@Composable
fun RemovedExercise(
    workouts: List<TodayWorkout>,
    exerciseId: String?,
    viewModel: EditSetViewModel,
    onClose: () -> Unit,
) {
    val groups = workouts.flatMap { it.exercises }.filter { it.exercise.id == exerciseId }
    groups.firstOrNull()?.let { group ->
        val language = LocalConfiguration.current.locales[0].language
        RemoveExerciseSheet(group.exercise, language, groups.flatMap { it.sets }, viewModel, onClose)
    }
}

/** The edit panel for the set with [editedId], while it is among the [workouts]. */
@Composable
fun EditedSet(
    workouts: List<TodayWorkout>,
    editedId: Long?,
    viewModel: EditSetViewModel,
    onClose: () -> Unit,
) {
    workouts.flatMap { it.exercises }.forEach { group ->
        group.sets.find { it.id == editedId }?.let { set ->
            EditSetSheet(group.exercise, set, viewModel, onClose)
        }
    }
}

// No item keys: with them a new exercise on top would appear above the visible part of the list.
@Composable
private fun TodayList(
    /** Null while loading: the map is neutral then and there is no list. */
    today: Today?,
    locale: Locale,
    bottomBar: Dp,
    onPeriod: (Int) -> Unit,
    onExercise: (String) -> Unit,
    onSet: (WorkoutSet) -> Unit,
    onRemove: (String) -> Unit,
    onDay: (LocalDate) -> Unit,
    onAllWorkouts: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomBar + 12.dp),
    ) {
        item { BodyMapCard(today?.intensity.orEmpty(), today?.period ?: DEFAULT_PERIOD, onPeriod) }
        if (today == null) return@LazyColumn
        if (!today.hasAnySets) {
            item {
                Text(
                    stringResource(R.string.add_first_set),
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        workoutList(today.workouts, locale, onExercise, onSet, onRemove)
        today.past?.let { past ->
            if (today.workouts.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.nothing_today),
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            workoutDay(past, locale, onDay)
            item {
                PrimaryButton(
                    onClick = onAllWorkouts,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    secondary = true,
                    minHeight = 48.dp,
                ) {
                    Text(stringResource(R.string.all_workouts), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * The sets of one day by workout and exercise. With a null [onExercise] a tap on a name does what a
 * long press on the card does: [onRemove].
 */
fun LazyListScope.workoutList(
    workouts: List<TodayWorkout>,
    locale: Locale,
    onExercise: ((String) -> Unit)?,
    onSet: (WorkoutSet) -> Unit,
    onRemove: (String) -> Unit,
) {
    workouts.forEach { workout ->
        if (workouts.size > 1) {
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
            val group = workout.exercises[index]
            // Without this a row would animate from the size of the exercise that was at its place.
            key(group.exercise.id) {
                ExerciseRow(
                    group,
                    locale,
                    first = index == 0,
                    last = index == workout.exercises.lastIndex,
                    onExercise,
                    onSet,
                    onRemove,
                )
            }
        }
    }
}

@Composable
private fun BodyMapCard(intensity: Map<MuscleZone, Float>, period: Int, onPeriod: (Int) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            BodyMap(intensity, Modifier.fillMaxWidth().height(340.dp).padding(top = 14.dp, bottom = 6.dp))
            Periods(period, onPeriod)
        }
    }
}

@Composable
private fun Periods(selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 14.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PERIODS.forEach { days ->
            val on = days == selected
            val start = if (on || days == PERIODS.first()) 24.dp else 12.dp
            val end = if (on || days == PERIODS.last()) 24.dp else 12.dp
            val description = pluralStringResource(R.plurals.days_value, days, days)
            val source = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .squish(rememberPress(source), x = 0.94f, y = 0.92f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(topStart = start, topEnd = end, bottomEnd = end, bottomStart = start))
                    .background(if (on) colors.primary else colors.background)
                    .selectable(
                        selected = on,
                        interactionSource = source,
                        indication = LocalIndication.current,
                        role = Role.RadioButton,
                    ) { onSelect(days) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    days.toString(),
                    color = if (on) colors.onPrimary else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** One set stays beside the name; more of them form a grid of equally wide chips under it. */
@Composable
private fun ExerciseRow(
    group: TodayExercise,
    locale: Locale,
    first: Boolean,
    last: Boolean,
    onExercise: ((String) -> Unit)?,
    onSet: (WorkoutSet) -> Unit,
    onRemove: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val remove = { onRemove(group.exercise.id) }
    val removeLabel = stringResource(R.string.delete_exercise)
    val seconds = stringResource(R.string.seconds_value)
    val values = group.sets.map { setValue(group.exercise.type, it, locale, seconds) }
    val style = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val widest = values.maxOf { measurer.measure(it, style, softWrap = false).size.width }
    val chipWidth = with(LocalDensity.current) { max(64.dp, widest.toDp() + 24.dp) }

    @Composable
    fun Name(modifier: Modifier) {
        Box(
            modifier = modifier
                .heightIn(min = 48.dp)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = removeLabel,
                    onLongClick = remove,
                    hapticFeedbackEnabled = false,
                    onClick = { if (onExercise == null) remove() else onExercise(group.exercise.id) },
                )
                .padding(start = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            NameWithSubtitle(
                AnnotatedString(group.exercise.name(locale.language)),
                group.exercise.englishSubtitle(locale.language)?.let(::AnnotatedString),
            )
        }
    }

    @Composable
    fun Chips() {
        group.sets.forEachIndexed { index, set ->
            // The surface is 44 dp high and takes 48 dp as a touch target.
            Surface(
                modifier = Modifier.width(chipWidth).minimumInteractiveComponentSize(),
                shape = CircleShape,
                color = colors.background,
            ) {
                Box(
                    Modifier
                        .combinedClickable(
                            role = Role.Button,
                            onLongClickLabel = removeLabel,
                            onLongClick = remove,
                            hapticFeedbackEnabled = false,
                        ) { onSet(set) }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(values[index], style = style, textAlign = TextAlign.Center)
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (last) 0.dp else 3.dp)
            .animateContentSize()
            // The free parts of the card; the name and the values have their own long press.
            .pointerInput(group.exercise.id) { detectTapGestures(onLongPress = { remove() }) },
        shape = groupShape(first, last),
        color = colors.surfaceContainer,
    ) {
        val padding = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
        if (group.sets.size == 1) {
            FlowRow(
                modifier = Modifier.heightIn(min = 64.dp).then(padding),
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Name(Modifier.weight(1f).widthIn(min = 128.dp))
                Chips()
            }
        } else {
            Column(padding) {
                Name(Modifier.fillMaxWidth())
                FlowRow(
                    Modifier.padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Chips()
                }
            }
        }
    }
}
