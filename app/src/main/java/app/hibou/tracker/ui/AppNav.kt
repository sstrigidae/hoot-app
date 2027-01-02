package app.hibou.tracker.ui

import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import app.hibou.tracker.R
import app.hibou.tracker.Shortcut
import app.hibou.tracker.ui.addiction.history.HistoryScreen
import app.hibou.tracker.ui.addiction.home.AddAddictionScreen
import app.hibou.tracker.ui.addiction.home.HomeScreen
import app.hibou.tracker.ui.addiction.home.HomeViewModel
import app.hibou.tracker.ui.addiction.relapse.ADDICTION_ID
import app.hibou.tracker.ui.addiction.relapse.RELAPSE_ID
import app.hibou.tracker.ui.addiction.relapse.RelapseScreen
import app.hibou.tracker.ui.addiction.stats.AddictionChartsScreen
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
import app.hibou.tracker.ui.sport.calendar.WorkoutsScreen
import app.hibou.tracker.ui.sport.charts.ChartsScreen
import app.hibou.tracker.ui.sport.exercise.EXERCISE_NAME
import app.hibou.tracker.ui.sport.exercise.ExerciseEditorScreen
import app.hibou.tracker.ui.sport.exercise.ExerciseScreen
import app.hibou.tracker.ui.sport.today.TodayScreen
import java.time.LocalDate

/** The two tabs are one destination: a pager under one bottom bar. */
private const val TABS = "tabs"
private const val SETTINGS = "settings"
private const val NEW_ADDICTION = "addiction/new"
private const val RELAPSE = "addiction/{$ADDICTION_ID}/relapse/{$RELAPSE_ID}"
private const val URGE = "addiction/{$ADDICTION_ID}/urge/{$URGE_ID}"
private const val HISTORY = "addiction/{$ADDICTION_ID}/history"
private const val ADDICTION_CHARTS = "addiction/{$ADDICTION_ID}/charts"
private const val PICKER = "picker"
private const val CALENDAR = "calendar"
/** The route of the screen that opened the day. */
private const val DAY_FROM = "from"
private const val DAY = "day/{$DAY_DATE}/{$DAY_FROM}"
private const val WORKOUTS = "workouts"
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
fun AppNav(navController: NavHostController, shortcut: Shortcut?, onShortcutOpened: () -> Unit) {
    val pager = rememberPagerState { Tab.entries.size }
    val entry by navController.currentBackStackEntryAsState()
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
    fun openDay(from: String): (LocalDate) -> Unit = { date ->
        navController.navigate("day/$date/$from") { launchSingleTop = true }
    }
    var exerciseDeleted by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        NavHost(
            navController,
            startDestination = TABS,
            enterTransition = { SpringMotion.enter() },
            exitTransition = { SpringMotion.exit() },
            popEnterTransition = { SpringMotion.popEnter() },
            popExitTransition = { SpringMotion.popExit() },
            predictivePopEnterTransition = { BackGestureMotion.popEnter() },
            predictivePopExitTransition = { BackGestureMotion.popExit() },
        ) {
            screen(TABS) {
                Tabs(
                    pager,
                    isOnTop = entry?.destination?.route == TABS,
                    sport = { bottomBar ->
                        TodayScreen(
                            bottomBar = bottomBar,
                            onExercise = openSet,
                            onDay = openDay(TABS),
                            onAllWorkouts = { navController.navigate(WORKOUTS) { launchSingleTop = true } },
                            actions = {
                                CalendarButton { navController.navigate(CALENDAR) { launchSingleTop = true } }
                                ChartsButton { navController.navigate(CHARTS) { launchSingleTop = true } }
                                SettingsButton(openSettings)
                            },
                        )
                    },
                    addiction = { bottomBar, resting ->
                        HomeScreen(
                            bottomBar = bottomBar,
                            resting = resting,
                            onAdd = { navController.navigate(NEW_ADDICTION) { launchSingleTop = true } },
                            onRelapse = { addictionId, relapseId ->
                                navController.navigate("addiction/$addictionId/relapse/$relapseId") {
                                    launchSingleTop = true
                                }
                            },
                            onUrge = { addictionId, urgeId ->
                                navController.navigate("addiction/$addictionId/urge/$urgeId") {
                                    launchSingleTop = true
                                }
                            },
                            onHistory = { addictionId ->
                                navController.navigate("addiction/$addictionId/history") { launchSingleTop = true }
                            },
                            onCharts = { addictionId ->
                                navController.navigate("addiction/$addictionId/charts") { launchSingleTop = true }
                            },
                            actions = { SettingsButton(openSettings) },
                        )
                    },
                    onAddSet = { navController.navigate(PICKER) { launchSingleTop = true } },
                    onAddAddiction = { navController.navigate(NEW_ADDICTION) { launchSingleTop = true } },
                )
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
            screen(ADDICTION_CHARTS) {
                AddictionChartsScreen(onBack = { navController.popBackStack(ADDICTION_CHARTS, inclusive = true) })
            }
            screen(URGE) { entry ->
                // The home screen's, which outlives this one and offers to undo.
                val home: HomeViewModel = viewModel(
                    remember(entry) { navController.getBackStackEntry(TABS) },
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
                    onDay = openDay(CALENDAR),
                )
            }
            screen(WORKOUTS) {
                WorkoutsScreen(
                    onBack = { navController.popBackStack(WORKOUTS, inclusive = true) },
                    onDay = openDay(WORKOUTS),
                )
            }
            screen(DAY) { entry ->
                // That of the screen the day was opened from, which outlives this one and offers to undo. Not
                // the previous entry of the controller: another screen can be over the day.
                val edit: EditSetViewModel = viewModel(
                    remember(entry) {
                        navController.getBackStackEntry(checkNotNull(entry.arguments?.getString(DAY_FROM)))
                    },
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
                    // Back to where adding started. A second tap during the transition finds nothing to pop.
                    onClose = {
                        val overUrge = runCatching { navController.getBackStackEntry(URGE) }.isSuccess
                        navController.popBackStack(if (overUrge) URGE else TABS, inclusive = false)
                    },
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
    }

    // After the NavHost, which gives the controller its graph.
    LaunchedEffect(shortcut) {
        if (shortcut != null) {
            openShortcut(shortcut, navController, pager)
            onShortcutOpened()
        }
    }
}

/** A shortcut used again comes back to its screen instead of opening another one. */
private suspend fun openShortcut(shortcut: Shortcut, navController: NavHostController, pager: PagerState) {
    when (shortcut) {
        Shortcut.ADD_SET -> if (!navController.popBackStack(PICKER, inclusive = false)) {
            navController.navigate(PICKER) { launchSingleTop = true }
        }
        Shortcut.URGE -> {
            val tabs = navController.getBackStackEntry(TABS)
            val urge = ViewModelProvider(tabs, HomeViewModel.Factory)[HomeViewModel::class].startUrgeFromShortcut()
            // Closing the timer leads to the addiction, where an urge taken back can be restored.
            pager.requestScrollToPage(Tab.ADDICTION.ordinal)
            if (urge == null) {
                navController.popBackStack(TABS, inclusive = false)
                return
            }
            val isOpen = navController.currentBackStackEntry?.arguments?.getString(URGE_ID) == "${urge.urgeId}"
            val route = "addiction/${urge.addictionId}/urge/${urge.urgeId}"
            if (!isOpen && !navController.popBackStack(route, inclusive = false)) {
                navController.navigate(route) { popUpTo(TABS) }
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
