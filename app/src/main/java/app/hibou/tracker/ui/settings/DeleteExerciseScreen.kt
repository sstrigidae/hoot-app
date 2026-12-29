package app.hibou.tracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.NameWithSubtitle
import app.hibou.tracker.ui.common.PrimaryButton

@Composable
fun DeleteExerciseScreen(
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: DeleteExerciseViewModel = viewModel(factory = DeleteExerciseViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    var typed by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(viewModel.missing) { if (viewModel.missing) onBack() }
    LaunchedEffect(viewModel.deleted) { if (viewModel.deleted) onDeleted() }

    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.delete_exercise, onBack)
        val loaded = data ?: return@Column
        val locale = LocalConfiguration.current.locales[0]
        Column(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                NameWithSubtitle(
                    AnnotatedString(loaded.exercise.name(locale.language)),
                    null,
                    nameModifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    if (loaded.setCount == 0) {
                        stringResource(R.string.delete_no_sets)
                    } else {
                        pluralStringResource(R.plurals.delete_sets, loaded.setCount, loaded.setCount)
                    },
                )
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.delete_type_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
            AppTextButton(
                onClick = { viewModel.delete(typed) },
                enabled = !viewModel.deleting && loaded.confirmedBy(typed),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 4.dp)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete_forever))
            }
            PrimaryButton(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Text(stringResource(R.string.cancel), textAlign = TextAlign.Center)
            }
        }
    }
}
