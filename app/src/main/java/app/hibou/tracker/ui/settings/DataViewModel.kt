package app.hibou.tracker.ui.settings

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.hibou.tracker.App
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.transfer.sportCsv
import java.io.OutputStream
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportResult { SAVED, FAILED }

class DataViewModel(
    private val repository: SportRepository,
    private val openFile: (Uri) -> OutputStream?,
) : ViewModel() {
    /** False while loading too. */
    val hasSets = repository.sets.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    var exporting by mutableStateOf(false)
        private set

    /** The message still to be shown. */
    var result by mutableStateOf<ExportResult?>(null)
        private set

    fun exportSport(file: Uri, language: String) {
        exporting = true
        result = null
        viewModelScope.launch {
            // Leaving the screen must not leave half a file.
            result = withContext(NonCancellable + Dispatchers.IO) {
                val csv = sportCsv(
                    repository.exercises.first(),
                    repository.sets.first(),
                    language,
                    ZoneId.systemDefault(),
                )
                // Whatever the app behind the chosen place throws, it is the same failure.
                try {
                    checkNotNull(openFile(file)).use { it.write(csv.toByteArray()) }
                    ExportResult.SAVED
                } catch (_: Exception) {
                    ExportResult.FAILED
                }
            }
            exporting = false
        }
    }

    fun resultShown() {
        result = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as App
                // "wt" cuts off the rest of a longer file that is being written over.
                DataViewModel(app.container.sportRepository) { app.contentResolver.openOutputStream(it, "wt") }
            }
        }
    }
}
