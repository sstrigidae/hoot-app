package app.hibou.tracker.ui.sport.calendar

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.ForgetUndoOnLeave
import app.hibou.tracker.ui.sport.addset.UndoDelete
import app.hibou.tracker.ui.sport.today.EditedSet
import app.hibou.tracker.ui.sport.today.RemovedExercise
import app.hibou.tracker.ui.sport.today.workoutList
import java.time.format.DateTimeFormatter

/** The sets of a past or the current day, which can be changed and deleted but not added. */
@Composable
fun DayScreen(
    onBack: () -> Unit,
    /** That of the screen before, so the undo of the last set outlives this one. */
    editViewModel: EditSetViewModel,
    viewModel: DayViewModel = viewModel(factory = DayViewModel.Factory),
) {
    val data by viewModel.workouts.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    var editedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var removedId by rememberSaveable { mutableStateOf<String?>(null) }
    var emptied by remember { mutableStateOf(false) }
    ForgetUndoOnLeave(editViewModel, keep = { emptied })
    LaunchedEffect(data) {
        if (viewModel.isEmpty()) {
            emptied = true
            onBack()
        }
    }

    val workouts = data.orEmpty()
    val date = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale)
        .format(viewModel.date)
    val title = if (workouts.isEmpty()) {
        date
    } else {
        val duration = stringResource(R.string.minutes_value, workouts.sumOf { it.minutes })
        stringResource(R.string.date_with_duration, date, duration)
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(title, onBack)
        Box(Modifier.weight(1f)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                workoutList(
                    workouts,
                    locale,
                    onExercise = null,
                    onSet = { set -> editedId = set.id },
                    onRemove = { removedId = it },
                )
            }
            UndoDelete(editViewModel, Modifier.align(Alignment.BottomCenter))
        }
    }

    EditedSet(workouts, editedId, editViewModel, onClose = { editedId = null })
    RemovedExercise(workouts, removedId, editViewModel, onClose = { removedId = null })
}
