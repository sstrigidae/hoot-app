package app.hibou.tracker.ui.sport.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.sport.addset.EditSetViewModel
import app.hibou.tracker.ui.sport.addset.UndoDelete
import app.hibou.tracker.ui.sport.today.workoutDay
import java.time.LocalDate
import java.time.ZoneId

/** All workout days, newest first. */
@Composable
fun WorkoutsScreen(
    onBack: () -> Unit,
    onDay: (LocalDate) -> Unit,
    viewModel: WorkoutsViewModel = viewModel(factory = WorkoutsViewModel.Factory),
    /** Shared with the day screen, which leaves its undo here. Ends with this screen. */
    editViewModel: EditSetViewModel = viewModel(factory = EditSetViewModel.Factory),
) {
    val data by viewModel.days.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            BackBar(stringResource(R.string.all_workouts), onBack)

            // No list while loading: an empty one would lose the place it was left at.
            val days = data ?: return@Column
            if (days.isEmpty()) {
                Text(
                    stringResource(R.string.calendar_empty),
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            ) {
                days.forEach { day ->
                    workoutDay(day, locale) { date ->
                        editViewModel.forget()
                        onDay(date)
                    }
                }
            }
        }
        val dates = data?.mapTo(mutableSetOf()) { it.date }
        UndoDelete(
            editViewModel,
            Modifier.align(Alignment.BottomCenter),
            offered = dates != null && offersUndo(editViewModel.deleted, dates, ZoneId.systemDefault()),
        )
    }
}
