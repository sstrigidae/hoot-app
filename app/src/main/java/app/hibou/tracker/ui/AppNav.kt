package app.hibou.tracker.ui

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import app.hibou.tracker.R
import app.hibou.tracker.ui.addiction.history.HistoryScreen
import app.hibou.tracker.ui.addiction.home.AddAddictionScreen
import app.hibou.tracker.ui.addiction.home.HomeScreen
import app.hibou.tracker.ui.addiction.home.HomeViewModel
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import app.hibou.tracker.ui.addiction.relapse.RELAPSE_ID
import app.hibou.tracker.ui.addiction.relapse.RelapseScreen
import app.hibou.tracker.ui.addiction.urge.URGE_ID
import app.hibou.tracker.ui.addiction.urge.UrgeScreen
import app.hibou.tracker.ui.settings.AddictionScreen
import app.hibou.tracker.ui.settings.AddictionsScreen
import app.hibou.tracker.ui.settings.CustomExercisesScreen
import app.hibou.tracker.ui.settings.DataScreen
import app.hibou.tracker.ui.settings.DeleteExerciseScreen
import app.hibou.tracker.ui.settings.SettingsScreen
import app.hibou.tracker.ui.settings.TriggersScreen
import app.hibou.tracker.ui.sport.addset.AddSetScreen
import app.hibou.tracker.ui.sport.addset.EXERCISE_ID
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.ExercisePickerScreen
import app.hibou.tracker.ui.sport.calendar.CalendarScreen
import app.hibou.tracker.ui.sport.calendar.DAY_DATE
import app.hibou.tracker.ui.sport.calendar.DayScreen
import app.hibou.tracker.ui.sport.charts.ChartsScreen
import app.hibou.tracker.ui.sport.exercise.EXERCISE_NAME
import app.hibou.tracker.ui.sport.exercise.ExerciseEditorScreen
import app.hibou.tracker.ui.sport.exercise.ExerciseScreen
import app.hibou.tracker.ui.sport.today.TodayScreen
import kotlin.math.abs

internal enum class Tab(
    val route: String,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
) {
    SPORT("sport", R.string.tab_sport, R.drawable.ic_sport),
    ADDICTION("addiction", R.string.tab_addiction, R.drawable.ic_addiction),
}

private const val SETTINGS = "settings"
private const val NEW_ADDICTION = "addiction/new"
private const val RELAPSE = "addiction/{$ADDICTION_ID}/relapse/{$RELAPSE_ID}"
private const val URGE = "addiction/{$ADDICTION_ID}/urge/{$URGE_ID}"
private const val HISTORY = "addiction/{$ADDICTION_ID}/history"
private const val PICKER = "picker"
private const val CALENDAR = "calendar"
private const val DAY = "day/{$DAY_DATE}"
private const val CHARTS = "charts"
private const val CHARTS_PICKER = "charts/picker"
private const val ADD_SET = "set/{$EXERCISE_ID}"
private const val NEW_EXERCISE = "exercise/new?$EXERCISE_NAME={$EXERCISE_NAME}"
private const val EDIT_EXERCISE = "exercise/edit/{$EXERCISE_ID}"
private const val CUSTOM_EXERCISES = "settings/exercises"
private const val DATA = "settings/data"
private const val ADDICTIONS = "settings/addictions"
private const val MANAGED_ADDICTION = "settings/addictions/{$ADDICTION_ID}"
private const val TRIGGERS = "settings/addictions/{$ADDICTION_ID}/triggers"
private const val PROGRESS = "progress/{$EXERCISE_ID}"
private const val DELETE_EXERCISE = "settings/exercises/delete/{$EXERCISE_ID}"

@Composable
fun AppNav(navController: NavHostController) {
    val entry by navController.currentBackStackEntryAsState()
    val currentTab = Tab.entries.find { it.route == entry?.destination?.route }
    val openSettings = { navController.navigate(SETTINGS) { launchSingleTop = true } }
    val openSet = { id: String -> navController.navigate("set/${Uri.encode(id)}") { launchSingleTop = true } }
    val editExercise = { id: String ->
        navController.navigate("exercise/edit/${Uri.encode(id)}") { launchSingleTop = true }
    }
    val openProgress = { id: String ->
        navController.navigate("progress/${Uri.encode(id)}") { launchSingleTop = true }
    }
    // Over the timer of an urge the set takes the place of the picker, so "Back" returns to the timer.
    val openPickedSet = { id: String ->
        navController.popBackStack(URGE, inclusive = false)
        openSet(id)
    }
    val openTab = { tab: Tab ->
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    var barHeight by rememberSaveable { mutableIntStateOf(0) }
    var exerciseDeleted by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box {
            NavHost(
                navController,
                startDestination = Tab.SPORT.route,
                enterTransition = { SpringMotion.enter(this) },
                exitTransition = { SpringMotion.exit(this) },
                popEnterTransition = { SpringMotion.popEnter(this) },
                popExitTransition = { SpringMotion.popExit(this) },
                predictivePopEnterTransition = { BackGestureMotion.popEnter(this) },
                predictivePopExitTransition = { BackGestureMotion.popExit(this) },
            ) {
                screen(Tab.SPORT.route) {
                    Box(Modifier.tabSwipe(Tab.SPORT, openTab)) {
                        TodayScreen(
                            bottomBar = with(LocalDensity.current) { barHeight.toDp() },
                            onExercise = openSet,
                            actions = {
                                CalendarButton { navController.navigate(CALENDAR) { launchSingleTop = true } }
                                ChartsButton { navController.navigate(CHARTS) { launchSingleTop = true } }
                                SettingsButton(openSettings)
                            },
                        )
                    }
                }
                screen(Tab.ADDICTION.route) {
                    Box(Modifier.tabSwipe(Tab.ADDICTION, openTab)) {
                        HomeScreen(
                            bottomBar = with(LocalDensity.current) { barHeight.toDp() },
                            onAdd = { navController.navigate(NEW_ADDICTION) { launchSingleTop = true } },
                            onRelapse = { addictionId, relapseId ->
                                navController.navigate("addiction/$addictionId/relapse/$relapseId") {
                                    launchSingleTop = true
                                }
                            },
                            onUrge = { addictionId, urgeId ->
                                navController.navigate("addiction/$addictionId/urge/$urgeId") { launchSingleTop = true }
                            },
                            onHistory = { addictionId ->
                                navController.navigate("addiction/$addictionId/history") { launchSingleTop = true }
                            },
                            actions = { SettingsButton(openSettings) },
                        )
                    }
                }
                screen(NEW_ADDICTION) {
                    AddAddictionScreen(onBack = { navController.popBackStack(NEW_ADDICTION, inclusive = true) })
                }
                screen(RELAPSE) {
                    RelapseScreen(onBack = { navController.popBackStack(RELAPSE, inclusive = true) })
                }
                screen(HISTORY) {
                    HistoryScreen(onBack = { navController.popBackStack(HISTORY, inclusive = true) })
                }
                screen(URGE) { entry ->
                    // The home screen's, which outlives this one and offers to undo.
                    val home: HomeViewModel = viewModel(
                        remember(entry) { navController.getBackStackEntry(Tab.ADDICTION.route) },
                        factory = HomeViewModel.Factory,
                    )
                    val close: () -> Unit = { navController.popBackStack(URGE, inclusive = true) }
                    UrgeScreen(
                        onDiscard = { urgeId ->
                            home.discardUrge(urgeId)
                            close()
                        },
                        onClose = close,
                        onAddSet = { navController.navigate(PICKER) { launchSingleTop = true } },
                        onRelapse = { addictionId, relapseId ->
                            navController.navigate("addiction/$addictionId/relapse/$relapseId") {
                                popUpTo(URGE) { inclusive = true }
                                launchSingleTop = true
                            }
                        },
                    )
                }
                // The same picker leads to "Set" when adding and to "Exercise" from the charts.
                fun picker(route: String, onSelect: (String) -> Unit) = screen(route) {
                    ExercisePickerScreen(
                        onBack = { navController.popBackStack(route, inclusive = true) },
                        onSelect = onSelect,
                        onCreate = { name ->
                            navController.navigate("exercise/new?$EXERCISE_NAME=${Uri.encode(name)}") {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                picker(PICKER, openPickedSet)
                picker(CHARTS_PICKER, openProgress)
                screen(CALENDAR) {
                    CalendarScreen(
                        onBack = { navController.popBackStack(CALENDAR, inclusive = true) },
                        onDay = { date -> navController.navigate("day/$date") { launchSingleTop = true } },
                    )
                }
                screen(DAY) { entry ->
                    // The calendar's, which outlives this one and offers to undo.
                    val edit: EditSetViewModel = viewModel(
                        remember(entry) { navController.getBackStackEntry(CALENDAR) },
                        factory = EditSetViewModel.Factory,
                    )
                    DayScreen(onBack = { navController.popBackStack(DAY, inclusive = true) }, editViewModel = edit)
                }
                screen(CHARTS) {
                    ChartsScreen(
                        onBack = { navController.popBackStack(CHARTS, inclusive = true) },
                        onExerciseProgress = {
                            navController.navigate(CHARTS_PICKER) { launchSingleTop = true }
                        },
                    )
                }
                screen(NEW_EXERCISE) {
                    ExerciseEditorScreen(
                        onBack = { navController.popBackStack(NEW_EXERCISE, inclusive = true) },
                        // The new exercise takes the editor's place, so "Back" returns to the picker.
                        onSaved = { id ->
                            navController.popBackStack(URGE, inclusive = false)
                            navController.navigate("set/${Uri.encode(id)}") {
                                popUpTo(NEW_EXERCISE) { inclusive = true }
                            }
                        },
                    )
                }
                screen(ADD_SET) {
                    AddSetScreen(
                        onBack = { navController.popBackStack(ADD_SET, inclusive = true) },
                        onEdit = editExercise,
                        onProgress = openProgress,
                    )
                }
                screen(PROGRESS) {
                    ExerciseScreen(onBack = { navController.popBackStack(PROGRESS, inclusive = true) })
                }
                screen(EDIT_EXERCISE) {
                    val close: () -> Unit = { navController.popBackStack(EDIT_EXERCISE, inclusive = true) }
                    ExerciseEditorScreen(onBack = close, onSaved = { close() })
                }
                screen(SETTINGS) {
                    SettingsScreen(
                        // Unlike a plain pop, this does nothing on a second tap during the transition.
                        onBack = { navController.popBackStack(SETTINGS, inclusive = true) },
                        onCustomExercises = {
                            navController.navigate(CUSTOM_EXERCISES) { launchSingleTop = true }
                        },
                        onAddictions = { navController.navigate(ADDICTIONS) { launchSingleTop = true } },
                        onData = { navController.navigate(DATA) { launchSingleTop = true } },
                    )
                }
                screen(ADDICTIONS) {
                    AddictionsScreen(
                        onBack = { navController.popBackStack(ADDICTIONS, inclusive = true) },
                        onAddiction = { id ->
                            navController.navigate("settings/addictions/$id") { launchSingleTop = true }
                        },
                    )
                }
                screen(MANAGED_ADDICTION) { entry ->
                    AddictionScreen(
                        onBack = { navController.popBackStack(MANAGED_ADDICTION, inclusive = true) },
                        onTriggers = {
                            val id = entry.arguments?.getString(ADDICTION_ID)
                            navController.navigate("settings/addictions/$id/triggers") { launchSingleTop = true }
                        },
                    )
                }
                screen(TRIGGERS) {
                    TriggersScreen(onBack = { navController.popBackStack(TRIGGERS, inclusive = true) })
                }
                screen(DATA) {
                    DataScreen(onBack = { navController.popBackStack(DATA, inclusive = true) })
                }
                screen(CUSTOM_EXERCISES) {
                    CustomExercisesScreen(
                        onBack = { navController.popBackStack(CUSTOM_EXERCISES, inclusive = true) },
                        onEdit = editExercise,
                        onProgress = openProgress,
                        onDelete = { id ->
                            navController.navigate("settings/exercises/delete/${Uri.encode(id)}") {
                                launchSingleTop = true
                            }
                        },
                        deleted = exerciseDeleted,
                        onDeletedShown = { exerciseDeleted = false },
                    )
                }
                screen(DELETE_EXERCISE) {
                    val close: () -> Unit = { navController.popBackStack(DELETE_EXERCISE, inclusive = true) }
                    DeleteExerciseScreen(
                        onBack = close,
                        onDeleted = {
                            exerciseDeleted = true
                            close()
                        },
                    )
                }
            }
            if (currentTab != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { barHeight = it.height }
                        .navigationBarsPadding()
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TabBar(selected = currentTab, onSelect = openTab)
                    val main = Modifier.weight(1f)
                    if (currentTab == Tab.SPORT) {
                        MainButton(
                            stringResource(R.string.add_set),
                            onClick = { navController.navigate(PICKER) { launchSingleTop = true } },
                            modifier = main,
                        )
                    } else {
                        // The screen's own model: its state decides what the button does.
                        AddictionButton(
                            viewModel(checkNotNull(entry), factory = HomeViewModel.Factory),
                            onAdd = { navController.navigate(NEW_ADDICTION) { launchSingleTop = true } },
                            modifier = main,
                        )
                    }
                }
            }
        }
    }
}

/** A destination with its own background, so that sliding screens do not show through each other. */
private fun NavGraphBuilder.screen(route: String, content: @Composable (NavBackStackEntry) -> Unit) {
    composable(route) { entry ->
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content(entry) }
    }
}

/** "Add addiction" without one, "I feel an urge" with one, nothing while loading. */
@Composable
private fun AddictionButton(viewModel: HomeViewModel, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val home by viewModel.home.collectAsStateWithLifecycle()
    val loaded = home ?: return
    if (loaded.current == null) {
        MainButton(stringResource(R.string.add_addiction), onAdd, modifier)
    } else {
        MainButton(stringResource(R.string.urge), viewModel::startUrge, modifier)
    }
}

/** The action of a tab, beside the tab bar. */
@Composable
private fun MainButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(28.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        ButtonLabel(label)
    }
}

/** The label in two lines, broken at the space nearest to its middle. */
internal fun inTwoLines(label: String): String {
    val space = label.indices.filter { label[it] == ' ' }.minByOrNull { abs(2 * it + 1 - label.length) }
        ?: return label
    return label.replaceRange(space, space + 1, "\n")
}

/** One line, or two when that does not fit; shrinks rather than cutting a word. */
@Composable
private fun ButtonLabel(label: String) {
    val style = MaterialTheme.typography.labelLarge.copy(lineHeight = 1.2.em, textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val fits = measurer.measure(label, style, softWrap = false).size.width <= constraints.maxWidth
        Text(
            if (fits) label else inTwoLines(label),
            style = style,
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
            softWrap = false,
            maxLines = if (fits) 1 else 2,
        )
    }
}

@Composable
private fun CalendarButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_calendar), stringResource(R.string.calendar))
    }
}

@Composable
private fun ChartsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_chart), stringResource(R.string.charts))
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
    }
}

@Composable
private fun TabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(32.dp),
        color = colors.surfaceContainer,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier
                .padding(6.dp)
                .height(IntrinsicSize.Min)
                .selectableGroup(),
        ) {
            Tab.entries.forEach { tab ->
                val isSelected = tab == selected
                val content = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .selectable(isSelected, role = Role.Tab) { onSelect(tab) },
                    color = if (isSelected) colors.secondaryContainer else Color.Transparent,
                    contentColor = content,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(min = 84.dp)
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(painterResource(tab.icon), contentDescription = null)
                        Text(
                            stringResource(tab.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
