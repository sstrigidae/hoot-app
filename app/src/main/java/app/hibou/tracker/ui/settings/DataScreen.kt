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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hibou.tracker.R
import app.hibou.tracker.data.transfer.BackupError
import app.hibou.tracker.data.transfer.CsvError
import app.hibou.tracker.ui.addiction.allBuiltinTriggerNames
import app.hibou.tracker.ui.addiction.builtinTriggerNames
import app.hibou.tracker.ui.common.AppTextButton
import app.hibou.tracker.ui.common.BackBar
import app.hibou.tracker.ui.common.SnackbarShape
import app.hibou.tracker.ui.common.groupShape
import app.hibou.tracker.ui.theme.LargeCardShape
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private const val MESSAGE_MILLIS = 5_000L

/** A quicker operation shows no indicator. */
private const val INDICATOR_AFTER_MILLIS = 300L

/** Apps disagree on the type of a CSV or JSON file, and a wrong one would make it impossible to choose. */
private val FILE_TYPES = arrayOf("*/*")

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
    val exportAddiction = rememberAddictionExport(viewModel)

    val hasRecords by viewModel.hasRecords.collectAsStateWithLifecycle()
    var warning by rememberSaveable { mutableStateOf(false) }
    val chooseBackup =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { file ->
            if (file != null) viewModel.exportBackup(file)
        }
    val chooseBackupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) viewModel.importBackup(file)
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
                    R.string.save_backup,
                    enabled = hasRecords && viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.EXPORT_BACKUP) SlowIndicator() },
                    shape = groupShape(first = true, last = false),
                ) { warning = true }
                RowCard(
                    R.string.restore_backup,
                    enabled = viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.IMPORT_BACKUP) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                ) { chooseBackupImport.launch(FILE_TYPES) }
                RowCard(
                    R.string.import_addiction_csv,
                    enabled = viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.IMPORT_ADDICTION) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                    onClick = importAddiction,
                )
                RowCard(
                    selected?.let { stringResource(R.string.export_named_addiction_csv, it.addiction.shownName(language)) }
                        ?: stringResource(R.string.export_addiction_csv),
                    enabled = selected?.hasRelapses == true && viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.EXPORT_ADDICTION) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                ) { selected?.let { exportAddiction(it.addiction.id) } }
                RowCard(
                    R.string.import_sport_csv,
                    enabled = viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.IMPORT_SPORT) SlowIndicator() },
                    shape = groupShape(first = false, last = false),
                ) { chooseSportImport.launch(FILE_TYPES) }
                RowCard(
                    R.string.export_sport_csv,
                    enabled = hasSets && viewModel.running == null,
                    trailing = { if (viewModel.running == DataAction.EXPORT_SPORT) SlowIndicator() },
                    shape = groupShape(first = false, last = true),
                ) { chooseFile.launch(datedName("hoot-sport", "csv")) }
            }
        }
        DataSnackbar(
            viewModel,
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        )
    }
    if (warning) {
        AlertDialog(
            shape = LargeCardShape,
            onDismissRequest = { warning = false },
            text = { Text(stringResource(R.string.backup_warning)) },
            confirmButton = {
                AppTextButton(
                    onClick = {
                        warning = false
                        chooseBackup.launch(datedName("hoot", "json"))
                    },
                ) {
                    Text(stringResource(R.string.choose_place))
                }
            },
            dismissButton = { AppTextButton(onClick = { warning = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    viewModel.toRestore?.let { question ->
        AlertDialog(
            shape = LargeCardShape,
            onDismissRequest = viewModel::cancelRestore,
            title = { Text(stringResource(R.string.replace_all_question)) },
            text = { Text(stringResource(R.string.replace_all_counts, question.backup.recordCount, question.inApp)) },
            confirmButton = {
                AppTextButton(onClick = viewModel::confirmRestore) { Text(stringResource(R.string.replace)) }
            },
            dismissButton = {
                AppTextButton(onClick = viewModel::cancelRestore) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    DataErrorDialog(viewModel)
}

/** With the local time, so that a new file is not saved over an older one. */
internal fun datedName(name: String, extension: String, time: LocalDateTime = LocalDateTime.now()): String =
    "$name-${DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm", Locale.ROOT).format(time)}.$extension"

/** Returns what opens the choice of a file with an addiction. */
@Composable
internal fun rememberAddictionImport(viewModel: DataViewModel): () -> Unit {
    val context = LocalContext.current
    // No file means that the choice was cancelled, which is not an error.
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file ->
        if (file != null) viewModel.importAddiction(file, allBuiltinTriggerNames())
    }
    return { chooseFile.launch(FILE_TYPES) }
}

/** Returns what opens the choice of a place for the CSV of the addiction with the given id. */
@Composable
internal fun rememberAddictionExport(viewModel: DataViewModel): (Long) -> Unit {
    // Saved, as the choice of a place may recreate the activity.
    var addictionId by rememberSaveable { mutableLongStateOf(0) }
    val language = LocalConfiguration.current.locales[0].language
    val builtinNames = builtinTriggerNames()
    val chooseFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { file ->
        if (file != null) viewModel.exportAddiction(addictionId, file, language, builtinNames)
    }
    return {
        addictionId = it
        chooseFile.launch(datedName("hoot-addiction", "csv"))
    }
}

/** What has been done, for a few seconds. */
@Composable
internal fun DataSnackbar(viewModel: DataViewModel, modifier: Modifier = Modifier) {
    val result = viewModel.result
    val text = when (result) {
        DataResult.Saved -> stringResource(R.string.saved)
        DataResult.BackupSaved -> stringResource(R.string.backup_saved)
        DataResult.Restored -> stringResource(R.string.backup_restored)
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
            .heightIn(min = 52.dp)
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
        DataResult.RestoreFailed -> stringResource(R.string.restore_failed)
        DataResult.SettingsNotRestored -> stringResource(R.string.settings_not_restored)
        is DataResult.InvalidBackup -> stringResource(
            when (result.error) {
                BackupError.NOT_A_BACKUP -> R.string.backup_invalid
                BackupError.NEWER_VERSION -> R.string.backup_newer
            },
        )
        is DataResult.InvalidCsv ->
            stringResource(R.string.csv_invalid, result.line, stringResource(csvErrorText(result.error)))
        else -> return
    }
    AlertDialog(
        shape = LargeCardShape,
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
