package app.hibou.tracker.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.ui.addiction.builtinTriggerNames
import app.hibou.tracker.ui.addiction.triggerLabel
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.bottomFade
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.rememberSheetClose
import app.hibou.tracker.ui.theme.LocalExtraColors

/** Stands for a new trigger; the ids in the database start at 1. */
private const val NEW = 0L

@Composable
fun TriggersScreen(
    onBack: () -> Unit,
    viewModel: TriggersViewModel = viewModel(factory = TriggersViewModel.Factory),
) {
    val triggers by viewModel.triggers.collectAsStateWithLifecycle()
    /** The id of the trigger in the panel, null while it is closed. */
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    fun edit(id: Long, current: String) {
        viewModel.resetResult()
        name = current
        editing = id
    }

    Column(Modifier.fillMaxSize()) {
        BackBar(R.string.triggers, onBack)
        val loaded = triggers ?: return@Column
        Column(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).bottomFade(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            ) {
                itemsIndexed(loaded, key = { _, trigger -> trigger.id }) { index, trigger ->
                    val label = triggerLabel(trigger)
                    // A hidden trigger slides to the end of the list.
                    Box(Modifier.animateItem()) {
                        TriggerRow(
                            trigger,
                            label,
                            first = index == 0,
                            last = index == loaded.lastIndex,
                            onRename = { edit(trigger.id, label) },
                            onHidden = { viewModel.setHidden(trigger, it) },
                        )
                    }
                }
            }
            PrimaryButton(
                onClick = { edit(NEW, "") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Text(stringResource(R.string.add_trigger), textAlign = TextAlign.Center)
            }
        }
    }

    editing?.let { id ->
        val builtinNames = builtinTriggerNames()
        NameSheet(
            name = name,
            onName = {
                name = it
                viewModel.resetResult()
            },
            error = viewModel.error,
            saved = viewModel.saved,
            onSave = { viewModel.save(id.takeIf { it != NEW }, name, builtinNames) },
            onClose = { editing = null },
        )
    }
}

@Composable
private fun TriggerRow(
    trigger: Trigger,
    label: String,
    first: Boolean,
    last: Boolean,
    onRename: () -> Unit,
    onHidden: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp),
        shape = groupShape(first, last),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onRename)
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                color = if (trigger.hidden) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            // The eye tells what the trigger is now: open while offered, crossed out while hidden.
            IconButton(onClick = { onHidden(!trigger.hidden) }, modifier = Modifier.padding(end = 8.dp)) {
                Icon(
                    painterResource(if (trigger.hidden) R.drawable.ic_hidden else R.drawable.ic_shown),
                    stringResource(if (trigger.hidden) R.string.show_trigger else R.string.hide_trigger, label),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(
    name: String,
    onName: (String) -> Unit,
    error: TriggerNameError?,
    /** The name is stored, so the panel slides away. */
    saved: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val close = rememberSheetClose(sheet)
    LaunchedEffect(saved) { if (saved) close(onClose) }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        containerColor = LocalExtraColors.current.sheet,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(
                value = name,
                onValueChange = onName,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                label = { Text(stringResource(R.string.addiction_name)) },
                isError = error != null,
                supportingText = errorText(error)?.let { text -> { Text(stringResource(text)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSave() }),
            )
            PrimaryButton(
                onClick = onSave,
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            ) {
                Text(stringResource(R.string.save), textAlign = TextAlign.Center)
            }
        }
    }
}

/** An empty name needs no text: it cannot be saved. */
private fun errorText(error: TriggerNameError?) = when (error) {
    TriggerNameError.SEPARATOR -> R.string.name_without_separator
    TriggerNameError.LINE_BREAK -> R.string.name_one_line
    TriggerNameError.TAKEN -> R.string.name_taken
    TriggerNameError.EMPTY, null -> null
}
