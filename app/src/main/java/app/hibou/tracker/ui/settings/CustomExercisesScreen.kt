package app.hibou.tracker.ui.settings

import android.icu.text.Collator
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.alphabetical

@Composable
fun CustomExercisesScreen(
    onBack: () -> Unit,
    onEdit: (exerciseId: String) -> Unit,
    onProgress: (exerciseId: String) -> Unit,
    viewModel: CustomExercisesViewModel = viewModel(factory = CustomExercisesViewModel.Factory),
) {
    val data by viewModel.exercises.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]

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
                val top = if (index == 0) 24.dp else 8.dp
                val end = if (index == sorted.lastIndex) 24.dp else 8.dp
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
                    shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = end, bottomEnd = end),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        exercise.name(locale.language),
                        Modifier
                            // An exercise with sets cannot be changed, so its row shows its progress.
                            .clickable(role = Role.Button) {
                                if (exercise.id in editable) onEdit(exercise.id) else onProgress(exercise.id)
                            }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                }
            }
        }
    }
}
