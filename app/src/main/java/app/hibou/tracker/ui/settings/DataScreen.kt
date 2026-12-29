package app.hibou.tracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.data.transfer.CsvError
import app.hibou.tracker.ui.addiction.builtinTriggerNames
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.SnackbarShape
import app.hibou.tracker.ui.common.groupShape
import kotlinx.coroutines.delay

private const val MESSAGE_MILLIS = 5_000L

/** A quicker operation shows no indicator. */
private const val INDICATOR_AFTER_MILLIS = 300L

/** Apps disagree on the type of a CSV file, and a wrong one would make it impossible to choose. */
private val CSV_TYPES = arrayOf("*/*")

@Composable
fun DataScreen(
    onBack: () -> Unit,
    viewModel: DataViewModel = viewModel(factory = DataViewModel.Factory),
) {
    val hasSets by viewModel.hasSets.collectAsStateWithLifecycle()
    val language = LocalConfiguration.current.locales[0].language
    // No file means that the choice was cancelled, which is not an error.
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { file ->
        if (file != null) viewModel.exportSport(file, language)
    }
    val importAddiction = rememberAddictionImport(viewModel)
    val chooseSportImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) viewModel.importSport(file)
    }
    val selected by viewModel.selectedAddiction.collectAsStateWithLifecycle()
    val builtinNames = builtinTriggerNames()
    val chooseAddictionFile =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { file ->
            if (file != null) viewModel.exportAddiction(file, builtinNames)
        }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            BackBar(R.string.data, onBack)
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    )
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                RowCard(
                    R.string.import_addiction_csv,
                    enabled = viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.IMPORT_ADDICTION) SlowIndicator() },
                    shape = groupShape(first = true, last = false),
                    onClick = importAddiction,
                )
                RowCard(
                    selected?.let { stringResource(R.string.export_named_addiction_csv, it.name) }
                        ?: stringResource(R.string.export_addiction_csv),
                    enabled = selected?.hasRelapses == true && viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.EXPORT_ADDICTION) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                ) { chooseAddictionFile.launch("addiction.csv") }
                RowCard(
                    R.string.import_sport_csv,
                    enabled = viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.IMPORT_SPORT) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                ) { chooseSportImport.launch(CSV_TYPES) }
                RowCard(
                    R.string.export_sport_csv,
                    enabled = hasSets && viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.EXPORT_SPORT) SlowIndicator() },
                    shape = groupShape(first = false, last = true),
                ) { chooseFile.launch("sport.csv") }
            }
        }
        DataSnackbar(
            viewModel,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        )
    }
    DataErrorDialog(viewModel)
}

/** Returns what opens the choice of a file with an addiction. */
@Composable
internal fun rememberAddictionImport(viewModel: DataViewModel): () -> Unit {
    val builtinNames = builtinTriggerNames()
    // No file means that the choice was cancelled, which is not an error.
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) viewModel.importAddiction(file, builtinNames)
    }
    return { chooseFile.launch(CSV_TYPES) }
}

/** What has been done, for a few seconds. */
@Composable
internal fun DataSnackbar(viewModel: DataViewModel, modifier: Modifier = Modifier) {
    val result = viewModel.result
    val text = when (result) {
        DataResult.Saved -> stringResource(R.string.saved)
        is DataResult.Imported -> stringResource(R.string.imported, result.added, result.skipped)
        else -> return
    }
    LaunchedEffect(result) {
        delay(MESSAGE_MILLIS)
        viewModel.resultShown()
    }
    Snackbar(
        modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = SnackbarShape,
        containerColor = MaterialTheme.colorScheme.onSurface,
        contentColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Text(text)
    }
}

@Composable
internal fun DataErrorDialog(viewModel: DataViewModel) {
    val text = when (val result = viewModel.result) {
        DataResult.SaveFailed -> stringResource(R.string.save_failed)
        DataResult.ReadFailed -> stringResource(R.string.read_failed)
        is DataResult.InvalidCsv ->
            stringResource(R.string.csv_invalid, result.line, stringResource(csvErrorText(result.error)))
        else -> return
    }
    AlertDialog(
        onDismissRequest = viewModel::resultShown,
        text = { Text(text) },
        confirmButton = {
            AppTextButton(onClick = viewModel::resultShown) { Text(stringResource(android.R.string.ok)) }
        },
    )
}

@StringRes
private fun csvErrorText(error: CsvError) = when (error) {
    CsvError.NO_HEADER -> R.string.csv_no_header
    CsvError.QUOTES -> R.string.csv_quotes
    CsvError.COLUMNS -> R.string.csv_columns
    CsvError.EMPTY_NAME -> R.string.csv_empty_name
    CsvError.DATE -> R.string.csv_date
    CsvError.END_NOT_AFTER_START -> R.string.csv_end_not_after_start
    CsvError.END_IN_FUTURE -> R.string.csv_end_in_future
    CsvError.IN_FUTURE -> R.string.csv_in_future
    CsvError.TYPE -> R.string.csv_type
    CsvError.OTHER_TYPE -> R.string.csv_other_type
    CsvError.VALUES -> R.string.csv_values
}

@Composable
private fun SlowIndicator() {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(INDICATOR_AFTER_MILLIS)
        slow = true
    }
    if (slow) CircularProgressIndicator(Modifier.size(24.dp))
}
