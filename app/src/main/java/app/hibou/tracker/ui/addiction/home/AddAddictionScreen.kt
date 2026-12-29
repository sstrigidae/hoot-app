package app.hibou.tracker.ui.addiction.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.momentText
import java.time.Instant

@Composable
fun AddAddictionScreen(
    onBack: () -> Unit,
    viewModel: AddAddictionViewModel = viewModel(factory = AddAddictionViewModel.Factory),
) {
    var name by rememberSaveable { mutableStateOf("") }
    /** Null means now. */
    var start by rememberSaveable { mutableStateOf<Instant?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    LaunchedEffect(viewModel.added) { if (viewModel.added) onBack() }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        BackBar(stringResource(R.string.add_addiction), onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    viewModel.nameChanged()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.addiction_name)) },
                supportingText = if (viewModel.nameTaken) {
                    { Text(stringResource(R.string.name_taken)) }
                } else {
                    null
                },
                isError = viewModel.nameTaken,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            MomentRow(
                label = stringResource(R.string.start),
                value = start?.let { momentText(context, it) } ?: stringResource(R.string.now),
            ) {
                focusManager.clearFocus()
                picking = true
            }
            if (viewModel.startInFuture) {
                Text(
                    stringResource(R.string.time_in_future),
                    Modifier.padding(horizontal = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        PrimaryButton(
            onClick = {
                focusManager.clearFocus()
                viewModel.add(name, start)
            },
            enabled = name.isNotBlank() && !viewModel.nameTaken && !viewModel.startInFuture,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Text(stringResource(R.string.add), textAlign = TextAlign.Center)
        }
    }

    if (picking) {
        MomentPicker(
            initial = start ?: Instant.now(),
            onPick = {
                picking = false
                start = it
                viewModel.startChanged(it)
            },
            onDismiss = { picking = false },
        )
    }
}
