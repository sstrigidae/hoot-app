package app.hibou.tracker.ui.sport.exercise

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.canSave
import app.hibou.tracker.domain.sport.nextLevel
import app.hibou.tracker.ui.sport.BodyFigures
import app.hibou.tracker.ui.sport.addset.levelColor
import app.hibou.tracker.ui.sport.names
import app.hibou.tracker.ui.theme.LocalExtraColors

@Composable
fun ExerciseEditorScreen(
    onBack: () -> Unit,
    onSaved: (exerciseId: String) -> Unit,
    viewModel: ExerciseEditorViewModel = viewModel(factory = ExerciseEditorViewModel.Factory),
) {
    LaunchedEffect(viewModel.missing) { if (viewModel.missing) onBack() }
    val initial = viewModel.initial ?: return
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var type by rememberSaveable { mutableStateOf(initial.type) }
    var zones by rememberSaveable { mutableStateOf(initial.zones) }
    var askDiscard by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // A name filled in from the search is not a change yet.
    val changed = ExerciseDraft(name, type, zones) != initial
    val leave = {
        focusManager.clearFocus()
        if (changed) askDiscard = true else onBack()
    }
    BackHandler(enabled = changed) { leave() }

    LaunchedEffect(viewModel.savedId) { viewModel.savedId?.let(onSaved) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = leave) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
            Text(
                stringResource(if (viewModel.isNew) R.string.new_exercise else R.string.edit_exercise),
                Modifier.padding(start = 4.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                enabled = !viewModel.zonesOnly,
                label = { Text(stringResource(R.string.exercise_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            )
            TypeChoice(type, enabled = !viewModel.zonesOnly) {
                focusManager.clearFocus()
                type = it
            }
            ZoneMap(zones)
            ZoneButtons(zones) { zone ->
                focusManager.clearFocus()
                val level = nextLevel(zones[zone])
                zones = if (level == null) zones - zone else zones + (zone to level)
            }
        }

        Button(
            onClick = {
                focusManager.clearFocus()
                viewModel.save(name, type, zones)
            },
            enabled = canSave(name, zones),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp)
                .heightIn(min = 72.dp),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Text(stringResource(R.string.save), fontSize = 18.sp, textAlign = TextAlign.Center)
        }
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(stringResource(R.string.discard_changes)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        askDiscard = false
                        onBack()
                    },
                ) {
                    Text(stringResource(R.string.discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { askDiscard = false }) { Text(stringResource(R.string.stay)) }
            },
        )
    }
}

@get:StringRes
private val ExerciseType.choiceLabel: Int
    get() = when (this) {
        ExerciseType.WEIGHT_REPS -> R.string.type_weight
        ExerciseType.BODYWEIGHT_REPS -> R.string.type_bodyweight
        ExerciseType.HOLD -> R.string.type_seconds
    }

@Composable
private fun TypeChoice(selected: ExerciseType, enabled: Boolean, onSelect: (ExerciseType) -> Unit) {
    // The row grows with its tallest label, so a large font is not clipped.
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        ExerciseType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(index, ExerciseType.entries.size),
                modifier = Modifier.fillMaxHeight().heightIn(min = 48.dp),
                enabled = enabled,
            ) {
                Text(stringResource(type.choiceLabel), textAlign = TextAlign.Center)
            }
        }
    }
}

/** A small map of the chosen zones. It is not tappable, the zones are too small for that. */
@Composable
private fun ZoneMap(zones: Map<MuscleZone, Involvement>) {
    val colors = LocalExtraColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        BodyFigures(Modifier.fillMaxWidth().height(220.dp).padding(vertical = 12.dp)) { zone ->
            zones[zone]?.let { levelColor(it, colors.heatLow, colors.heatHigh) } ?: colors.zoneIdle
        }
    }
}

@get:StringRes
private val Involvement.zoneLabel: Int
    get() = when (this) {
        Involvement.PRIMARY -> R.string.zone_primary
        Involvement.SECONDARY -> R.string.zone_secondary
        Involvement.MINOR -> R.string.zone_minor
    }

@Composable
private fun ZoneButtons(zones: Map<MuscleZone, Involvement>, onTap: (MuscleZone) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val heat = LocalExtraColors.current
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MuscleZone.entries.chunked(2).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { zone ->
                    val level = zones[zone]
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = MaterialTheme.shapes.large,
                        color = if (level == null) colors.surfaceContainer else colors.secondaryContainer,
                        contentColor = if (level == null) colors.onSurface else colors.onSecondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable(role = Role.Button) { onTap(zone) }
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(names(listOf(zone)).replaceFirstChar { it.titlecase(locale) })
                                if (level != null) {
                                    Text(
                                        stringResource(level.zoneLabel),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            if (level != null) {
                                val dot = levelColor(level, heat.heatLow, heat.heatHigh)
                                Box(Modifier.size(14.dp).background(dot, CircleShape))
                            }
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
