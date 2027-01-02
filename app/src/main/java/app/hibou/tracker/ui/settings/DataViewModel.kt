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
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.BackupRepository
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.AddictionCsv
import app.hibou.tracker.data.transfer.Backup
import app.hibou.tracker.data.transfer.BackupError
import app.hibou.tracker.data.transfer.BackupJson
import app.hibou.tracker.data.transfer.CsvError
import app.hibou.tracker.data.transfer.SportCsv
import app.hibou.tracker.data.transfer.addictionCsv
import app.hibou.tracker.data.transfer.backupJson
import app.hibou.tracker.data.transfer.parseAddictionCsv
import app.hibou.tracker.data.transfer.parseSportCsv
import app.hibou.tracker.data.transfer.sportCsv
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Far more than a real file has, and little enough to hold in memory. */
const val MAX_IMPORT_BYTES = 10 * 1024 * 1024

/** Decades of records. A larger backup is not saved either, because it could not be restored. */
const val MAX_BACKUP_BYTES = 50 * 1024 * 1024

enum class DataAction { EXPORT_BACKUP, IMPORT_BACKUP, IMPORT_ADDICTION, EXPORT_ADDICTION, IMPORT_SPORT, EXPORT_SPORT }

/** A checked file that waits for the answer whether to replace the [inApp] records. */
data class BackupToRestore(val backup: Backup, val inApp: Int)

/** The selected addiction, as the export of it needs to show it. */
data class SelectedAddiction(val addiction: Addiction, val hasRelapses: Boolean)

sealed interface DataResult {
    data object Saved : DataResult

    data object SaveFailed : DataResult

    data class Imported(val added: Int, val skipped: Int) : DataResult

    data class InvalidCsv(val line: Int, val error: CsvError) : DataResult

    data object ReadFailed : DataResult

    data object BackupSaved : DataResult

    data object Restored : DataResult

    data class InvalidBackup(val error: BackupError) : DataResult

    /** The old data is still there. */
    data object RestoreFailed : DataResult

    data object SettingsNotRestored : DataResult
}

class DataViewModel(
    private val repository: SportRepository,
    private val addictions: AddictionRepository,
    private val settings: SettingsStore,
    private val backups: BackupRepository,
    private val openInput: (Uri) -> InputStream?,
    private val openOutput: (Uri) -> OutputStream?,
    private val maxBackupBytes: Int = MAX_BACKUP_BYTES,
) : ViewModel() {
    /** False while loading too. */
    val hasSets = repository.sets.map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** False while loading too. */
    val hasRecords = backups.recordCount.map { it > 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** The same one as on the home screen. */
    private val selected = combine(addictions.addictions, settings.lastAddictionId) { all, lastId ->
        all.find { it.id == lastId } ?: all.firstOrNull()
    }

    /** Null while loading, and without addictions. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedAddiction = selected
        .flatMapLatest { addiction ->
            if (addiction == null) {
                flowOf(null)
            } else {
                addictions.relapses(addiction.id).map { SelectedAddiction(addiction, it.isNotEmpty()) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The ids of the addictions that have relapses, so something to export. Empty while loading. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val exportable = addictions.addictions
        .flatMapLatest { all ->
            combine(all.map { addiction -> addictions.relapses(addiction.id).map { addiction.id to it.isNotEmpty() } }) {
                it.filter { (_, hasRelapses) -> hasRelapses }.map { (id, _) -> id }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** One at a time. */
    var running by mutableStateOf<DataAction?>(null)
        private set

    /** The message still to be shown. */
    var result by mutableStateOf<DataResult?>(null)
        private set

    /** The question still to be answered. */
    var toRestore by mutableStateOf<BackupToRestore?>(null)
        private set

    /** Writes only what [importBackup] would accept. */
    fun exportBackup(file: Uri) = run(DataAction.EXPORT_BACKUP) {
        val text = try {
            backupJson(backups.backup(Instant.now()))
        } catch (_: Exception) {
            return@run DataResult.SaveFailed
        }
        val restorable = text.toByteArray().size <= maxBackupBytes && backups.parse(text) is BackupJson.Valid
        if (!restorable) return@run DataResult.SaveFailed
        val result = save(file, text)
        if (result == DataResult.Saved) DataResult.BackupSaved else result
    }

    /** Restores the file at once if there is nothing to lose, and asks first if there is. */
    fun importBackup(file: Uri) = run(DataAction.IMPORT_BACKUP) {
        val text = read(file, maxBackupBytes) ?: return@run DataResult.ReadFailed
        when (val json = backups.parse(text)) {
            is BackupJson.Invalid -> DataResult.InvalidBackup(json.error)
            is BackupJson.Valid -> {
                val inApp = backups.recordCount.first()
                if (inApp == 0) {
                    restore(json.backup)
                } else {
                    toRestore = BackupToRestore(json.backup, inApp)
                    null
                }
            }
        }
    }

    /** Does nothing without a question, so a double tap restores once. */
    fun confirmRestore() {
        val backup = toRestore?.backup ?: return
        toRestore = null
        run(DataAction.IMPORT_BACKUP) { restore(backup) }
    }

    fun cancelRestore() {
        toRestore = null
    }

    private suspend fun restore(backup: Backup): DataResult {
        try {
            backups.replaceRecords(backup)
        } catch (_: Exception) {
            return DataResult.RestoreFailed
        }
        return try {
            backups.replaceSettings(backup)
            DataResult.Restored
        } catch (_: IOException) {
            DataResult.SettingsNotRestored
        }
    }

    fun exportSport(file: Uri, language: String) = run(DataAction.EXPORT_SPORT) {
        val csv = sportCsv(
            repository.exercises.first(),
            repository.sets.first(),
            language,
            ZoneId.systemDefault(),
        )
        save(file, csv)
    }

    /** [builtinNames] are the starting triggers in the language on the screen. */
    fun exportAddiction(addictionId: Long, file: Uri, language: String, builtinNames: Map<BuiltinTrigger, String>) =
        run(DataAction.EXPORT_ADDICTION) {
            val addiction = addictions.addictions.first().find { it.id == addictionId }
                ?: return@run DataResult.SaveFailed
            val history = addictions.history(addiction.id).first()
            // A custom addiction can have the shown name of a preset, and an import would find that one.
            val shown = addiction.shownName(language)
            val name = if (addictions.findAddiction(shown) == addiction.id) shown else addiction.name
            save(file, addictionCsv(name, history, builtinNames, ZoneId.systemDefault()))
        }

    // Whatever the app behind the chosen place throws, it is the same failure.
    private fun save(file: Uri, text: String): DataResult = try {
        checkNotNull(openOutput(file)).use { it.write(text.toByteArray()) }
        DataResult.Saved
    } catch (_: Exception) {
        DataResult.SaveFailed
    }

    /** [builtinNames] are the starting triggers in every language. */
    fun importAddiction(file: Uri, builtinNames: Map<BuiltinTrigger, List<String>>) = run(DataAction.IMPORT_ADDICTION) {
        val text = read(file) ?: return@run DataResult.ReadFailed
        val zone = ZoneId.systemDefault()
        when (val csv = parseAddictionCsv(text, zone, Instant.now())) {
            is AddictionCsv.Invalid -> DataResult.InvalidCsv(csv.line, csv.error)
            is AddictionCsv.Valid -> {
                val count = addictions.importRelapses(csv.rows, zone, builtinNames)
                // The one of the first row, if the file has several.
                val name = csv.rows.firstOrNull()?.addiction
                name?.let { addictions.findAddiction(it) }?.let { settings.setLastAddictionId(it) }
                DataResult.Imported(count.added, count.skipped)
            }
        }
    }

    fun importSport(file: Uri) = run(DataAction.IMPORT_SPORT) {
        val text = read(file) ?: return@run DataResult.ReadFailed
        val zone = ZoneId.systemDefault()
        when (val csv = parseSportCsv(text, repository.exercises.first(), zone, Instant.now())) {
            is SportCsv.Invalid -> DataResult.InvalidCsv(csv.line, csv.error)
            is SportCsv.Valid -> {
                val count = repository.importSets(csv.rows, zone)
                DataResult.Imported(count.added, count.skipped)
            }
        }
    }

    /** Null if the file cannot be read or is larger than [limit]. */
    private fun read(file: Uri, limit: Int = MAX_IMPORT_BYTES): String? = try {
        val bytes = checkNotNull(openInput(file)).use { it.readAtMost(limit + 1) }
        check(bytes.size <= limit)
        // Unlike String(bytes), it refuses a file that is not UTF-8.
        Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
    } catch (_: Exception) {
        null
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val read = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (read.size() < limit) {
            val count = read(buffer, 0, minOf(buffer.size, limit - read.size()))
            if (count < 0) break
            read.write(buffer, 0, count)
        }
        return read.toByteArray()
    }

    private fun run(action: DataAction, work: suspend () -> DataResult?) {
        if (running != null) return
        running = action
        result = null
        viewModelScope.launch {
            // Leaving the screen must not leave half a file.
            result = withContext(NonCancellable + Dispatchers.IO) { work() }
            running = null
        }
    }

    fun resultShown() {
        result = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as App
                DataViewModel(
                    app.container.sportRepository,
                    app.container.addictionRepository,
                    app.container.settings,
                    app.container.backupRepository,
                    openInput = { app.contentResolver.openInputStream(it) },
                    // "wt" cuts off the rest of a longer file that is being written over.
                    openOutput = { app.contentResolver.openOutputStream(it, "wt") },
                )
            }
        }
    }
}
