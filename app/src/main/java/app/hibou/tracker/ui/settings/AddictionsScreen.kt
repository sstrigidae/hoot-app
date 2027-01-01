package app.hibou.tracker.ui.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.addiction.OwlColorRow
import app.hibou.tracker.ui.addiction.addictionName
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.shelf
import app.hibou.tracker.ui.theme.LargeCardShape

@Composable
fun AddictionsScreen(
    onBack: () -> Unit,
    onAddiction: (addictionId: Long) -> Unit,
    viewModel: AddictionsViewModel = viewModel(factory = AddictionsViewModel.Factory),
) {
    val addictions by viewModel.addictions.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.addictions, onBack)
        val loaded = addictions ?: return@Column
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (loaded.isEmpty()) {
                Text(
                    stringResource(R.string.no_addictions_yet),
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            loaded.forEachIndexed { index, addiction ->
                val shape = groupShape(first = index == 0, last = index == loaded.lastIndex)
                Surface(
                    modifier = Modifier.fillMaxWidth().shelf(shape, 2.dp),
                    shape = shape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        addictionName(addiction),
                        Modifier
                            .clickable(role = Role.Button) { onAddiction(addiction.id) }
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                    )
                }
            }
        }
    }
}

/** One addiction: its name, the colour of a custom one, the way to its triggers and deleting it. */
@Composable
fun AddictionScreen(
    onBack: () -> Unit,
    onTriggers: () -> Unit,
    viewModel: AddictionViewModel = viewModel(factory = AddictionViewModel.Factory),
) {
    val data by viewModel.data.collectAsStateWithLifecycle()
    var asking by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(viewModel.missing) { if (viewModel.missing) onBack() }

    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.tab_addiction, onBack)
        val loaded = data ?: return@Column
        val shownName = addictionName(loaded.addiction)
        // Starts again with another shown name: in another language, or when a typed name turns out to be a preset.
        var name by key(shownName) { rememberSaveable { mutableStateOf(shownName) } }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    viewModel.nameChanged()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.addiction_name)) },
                isError = viewModel.nameTaken,
                supportingText = if (viewModel.nameTaken) {
                    { Text(stringResource(R.string.name_taken)) }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            PrimaryButton(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.rename(name)
                },
                enabled = name.isNotBlank() && name.trim() != shownName,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
            if (loaded.addiction.preset == null) {
                OwlColorRow(loaded.addiction.owlColor, viewModel::setOwlColor)
            }
            RowCard(R.string.triggers, onClick = onTriggers)
            AppTextButton(
                onClick = { asking = true },
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete))
            }
        }

        if (asking) {
            AlertDialog(
                shape = LargeCardShape,
                onDismissRequest = { asking = false },
                title = { Text(stringResource(R.string.delete_addiction_question, shownName)) },
                text = {
                    Text(
                        pluralStringResource(
                            R.plurals.delete_addiction_relapses,
                            loaded.relapseCount,
                            loaded.relapseCount,
                        ),
                    )
                },
                confirmButton = {
                    AppTextButton(
                        onClick = {
                            asking = false
                            viewModel.delete()
                        },
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                },
                dismissButton = { AppTextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
}
