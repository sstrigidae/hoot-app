package app.hibou.tracker.ui.addiction.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.presetNamed
import app.hibou.tracker.ui.addiction.OwlColorRow
import app.hibou.tracker.ui.addiction.addictionOwl
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.MomentPicker
import app.hibou.tracker.ui.common.MomentRow
import app.hibou.tracker.ui.common.OWL_HEIGHT
import app.hibou.tracker.ui.common.OwlPicture
import app.hibou.tracker.ui.common.PrimaryButton
import app.hibou.tracker.ui.common.bottomFade
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.common.momentText
import app.hibou.tracker.ui.common.shelf
import java.time.Instant

@Composable
fun AddAddictionScreen(
    onBack: () -> Unit,
    viewModel: AddAddictionViewModel = viewModel(factory = AddAddictionViewModel.Factory),
) {
    var name by rememberSaveable { mutableStateOf("") }
    /** Chosen from the list, instead of a name. */
    var preset by rememberSaveable { mutableStateOf<AddictionPreset?>(null) }
    var owlColor by rememberSaveable { mutableStateOf<PaletteColor?>(null) }
    val custom = name.isNotBlank() && presetNamed(name) == null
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
                .bottomFade()
                .verticalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    preset = null
                    viewModel.nameChanged()
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.own_addiction_name)) },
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
            if (custom) {
                OwlColorRow(owlColor) {
                    focusManager.clearFocus()
                    owlColor = it
                }
            }
            MomentRow(
                label = stringResource(R.string.last_time),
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
            if (viewModel.presets.isNotEmpty()) {
                PresetList(viewModel.presets, preset) {
                    focusManager.clearFocus()
                    name = ""
                    viewModel.nameChanged()
                    preset = it
                }
            }
        }

        PrimaryButton(
            onClick = {
                focusManager.clearFocus()
                viewModel.add(preset?.nameEn ?: name, start, owlColor.takeIf { custom })
            },
            enabled = (preset != null || name.isNotBlank()) && !viewModel.nameTaken && !viewModel.startInFuture,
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

@Composable
private fun PresetList(presets: List<AddictionPreset>, chosen: AddictionPreset?, onChoose: (AddictionPreset) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val language = LocalConfiguration.current.locales[0].language
    Text(
        stringResource(R.string.choose_addiction),
        Modifier.padding(start = 8.dp, top = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
    )
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        presets.forEachIndexed { index, preset ->
            val on = preset == chosen
            val shape = groupShape(first = index == 0, last = index == presets.lastIndex)
            Surface(
                modifier = Modifier.fillMaxWidth().shelf(shape, 2.dp),
                shape = shape,
                color = if (on) colors.secondaryContainer else colors.surfaceContainer,
                contentColor = if (on) colors.onSecondaryContainer else colors.onSurface,
            ) {
                Row(
                    Modifier
                        .selectable(on, role = Role.RadioButton) { onChoose(preset) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // As wide as the widest owl, so the names stand in line.
                    Box(Modifier.width(46.dp)) {
                        OwlPicture(addictionOwl(preset, null), Modifier.height(OWL_HEIGHT))
                    }
                    Text(preset.name(language), Modifier.weight(1f))
                    if (on) Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                }
            }
        }
    }
}
