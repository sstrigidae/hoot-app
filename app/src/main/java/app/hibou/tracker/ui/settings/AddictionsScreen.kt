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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
                val top = if (index == 0) 24.dp else 8.dp
                val bottom = if (index == loaded.lastIndex) 24.dp else 8.dp
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(
                        topStart = top,
                        topEnd = top,
                        bottomStart = bottom,
                        bottomEnd = bottom,
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        addiction.name,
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

/** One addiction: its name, the way to its triggers and deleting it. */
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
        var name by rememberSaveable { mutableStateOf(loaded.addiction.name) }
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
            Button(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.rename(name)
                },
                enabled = name.isNotBlank() && name.trim() != loaded.addiction.name,
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
            RowCard(R.string.triggers, onClick = onTriggers)
            TextButton(
                onClick = { asking = true },
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.delete))
            }
        }

        if (asking) {
            AlertDialog(
                onDismissRequest = { asking = false },
                title = { Text(stringResource(R.string.delete_addiction_question, loaded.addiction.name)) },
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
                    TextButton(
                        onClick = {
                            asking = false
                            viewModel.delete()
                        },
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                },
                dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }
    }
}
