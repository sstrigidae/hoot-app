package app.hibou.tracker.ui.settings

import android.icu.text.Collator
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.alphabetical
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.SnackbarShape
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.shelf
import kotlinx.coroutines.delay
import java.util.Locale

private const val DELETED_MILLIS = 5_000L

@Composable
fun CustomExercisesScreen(
    onBack: () -> Unit,
    onEdit: (exerciseId: String) -> Unit,
    onProgress: (exerciseId: String) -> Unit,
    onDelete: (exerciseId: String) -> Unit,
    /** An exercise has just been deleted. */
    deleted: Boolean,
    onDeletedShown: () -> Unit,
    viewModel: CustomExercisesViewModel = viewModel(factory = CustomExercisesViewModel.Factory),
) {
    val data by viewModel.exercises.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val deleteLabel = stringResource(R.string.delete_exercise)
    // Leaving the screen ends the message; a rotation does not.
    val activity = LocalActivity.current
    val endMessage by rememberUpdatedState(onDeletedShown)
    DisposableEffect(Unit) {
        onDispose {
            if (activity?.isChangingConfigurations != true) endMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        ExerciseList(data, locale, deleteLabel, onBack, onEdit, onProgress, onDelete)
        if (deleted) {
            LaunchedEffect(Unit) {
                delay(DELETED_MILLIS)
                onDeletedShown()
            }
            Snackbar(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .heightIn(min = 52.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = SnackbarShape,
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(stringResource(R.string.exercise_deleted))
            }
        }
    }
}

@Composable
private fun ExerciseList(
    data: List<OwnExercise>?,
    locale: Locale,
    deleteLabel: String,
    onBack: () -> Unit,
    onEdit: (exerciseId: String) -> Unit,
    onProgress: (exerciseId: String) -> Unit,
    onDelete: (exerciseId: String) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.custom_exercises, onBack)
        val loaded = data ?: return@Column
        if (loaded.isEmpty()) {
            Text(
                stringResource(R.string.no_custom_exercises),
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        val editable = loaded.filter { it.editable }.mapTo(mutableSetOf()) { it.exercise.id }
        val sorted = alphabetical(loaded.map { it.exercise }, locale.language, Collator.getInstance(locale))
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottom + 12.dp),
        ) {
            itemsIndexed(sorted, key = { _, exercise -> exercise.id }) { index, exercise ->
                val shape = groupShape(first = index == 0, last = index == sorted.lastIndex)
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp).shelf(shape, 2.dp),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    NameWithSubtitle(
                        AnnotatedString(exercise.name(locale.language)),
                        null,
                        Modifier
                            // The row of an exercise that cannot be changed shows its progress.
                            // Deleting is hidden on purpose: only a long press, with nothing that hints at it.
                            .combinedClickable(role = Role.Button, onLongClick = { onDelete(exercise.id) }) {
                                if (exercise.id in editable) onEdit(exercise.id) else onProgress(exercise.id)
                            }
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction(deleteLabel) {
                                        onDelete(exercise.id)
                                        true
                                    },
                                )
                            }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                }
            }
        }
    }
}
