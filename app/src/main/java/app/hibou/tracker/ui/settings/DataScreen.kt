package app.hibou.tracker.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.delay

private const val SAVED_MILLIS = 5_000L

/** A quicker operation shows no indicator. */
private const val INDICATOR_AFTER_MILLIS = 300L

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
            ) {
                RowCard(
                    R.string.export_sport_csv,
                    enabled = hasSets && !viewModel.exporting,
                    trailing = { if (viewModel.exporting) SlowIndicator() },
                ) { chooseFile.launch("sport.csv") }
            }
        }
        if (viewModel.result == ExportResult.SAVED) {
            LaunchedEffect(Unit) {
                delay(SAVED_MILLIS)
                viewModel.resultShown()
            }
            Snackbar(
                Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                containerColor = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Text(stringResource(R.string.saved))
            }
        }
    }
    if (viewModel.result == ExportResult.FAILED) {
        AlertDialog(
            onDismissRequest = viewModel::resultShown,
            text = { Text(stringResource(R.string.save_failed)) },
            confirmButton = {
                TextButton(onClick = viewModel::resultShown) { Text(stringResource(android.R.string.ok)) }
            },
        )
    }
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
