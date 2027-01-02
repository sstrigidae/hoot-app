package app.hibou.tracker.ui.settings

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.BackupRepository
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.BackupError
import app.hibou.tracker.data.transfer.CsvError
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DataViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val addictions = AddictionRepository(database.addictionDao())
    private val file = Uri.parse("content://test/file.csv")

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val settings = SettingsStore(
        PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "settings.preferences_pb") },
    )

    private val backups = BackupRepository(database.backupDao(), emptyList(), settings)

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private suspend fun export(open: (Uri) -> OutputStream?): DataResult? =
        DataViewModel(repository, addictions, settings, backups, { null }, open).resultOf { exportSport(file, "en") }

    private suspend fun import(open: (Uri) -> InputStream?): DataResult? =
        DataViewModel(repository, addictions, settings, backups, open, { null }).resultOf {
            importAddiction(file, BuiltinTrigger.entries.associateWith { listOf(it.name) })
        }

    private suspend fun DataViewModel.resultOf(action: DataViewModel.() -> Unit): DataResult? {
        action()
        withTimeout(5_000) {
            while (running != null) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }
        return result
    }

    @Test
    fun theSetsAreWrittenToTheFile() = runBlocking {
        val zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample hold", ExerciseType.HOLD, zones)
        repository.addSet(WorkoutSet(exerciseId = id, at = Instant.parse("2020-01-01T08:00:00Z"), seconds = 30))
        val written = ByteArrayOutputStream()

        assertEquals(DataResult.Saved, export { written })

        assertTrue(written.toString("UTF-8").endsWith(",Sample hold,HOLD,,,30\r\n"))
    }

    @Test
    fun aFileThatCannotBeWrittenIsAFailure() = runBlocking {
        assertEquals(DataResult.SaveFailed, export { throw IOException() })
        assertEquals(DataResult.SaveFailed, export { null })
    }

    @Test
    fun anAddictionThatIsNotSelectedIsExportedWithItsOwnRelapses() = runBlocking {
        val other = addictions.addAddiction("Another example", Instant.EPOCH)!!
        addictions.addRelapse(other, Instant.parse("2020-01-01T08:00:00Z"))
        val id = addictions.addAddiction("Example", Instant.EPOCH)!!
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        settings.setLastAddictionId(id)
        val written = ByteArrayOutputStream()

        val result = DataViewModel(repository, addictions, settings, backups, { null }, { written })
            .resultOf { exportAddiction(other, file, "en", BuiltinTrigger.entries.associateWith { it.name }) }

        assertEquals(DataResult.Saved, result)
        val row = written.toString("UTF-8").trim().lines().drop(1).single()
        assertEquals("Another example", row.substringBefore(','))
        assertTrue(row, "2020-01-01" in row)
        assertFalse(row, "2020-01-02" in row)
        assertEquals(id, settings.lastAddictionId.first())
    }

    @Test
    fun onlyAnAddictionWithARelapseCanBeExported() = runBlocking {
        addictions.addAddiction("Another example", Instant.EPOCH)
        val id = addictions.addAddiction("Example", Instant.EPOCH)!!
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        val viewModel = DataViewModel(repository, addictions, settings, backups, { null }, { null })
        val collecting = launch(Dispatchers.Unconfined) { viewModel.exportable.collect {} }

        withTimeout(5_000) {
            while (viewModel.exportable.value != setOf(id)) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }
        collecting.cancel()
    }

    @Test
    fun theExportNamesTheSelectedAddictionAndNeedsARelapse() = runBlocking {
        addictions.addAddiction("Another example", Instant.EPOCH)
        val id = addictions.addAddiction("Example", Instant.EPOCH)!!
        settings.setLastAddictionId(id)
        val viewModel = DataViewModel(repository, addictions, settings, backups, { null }, { null })
        val collecting = launch(Dispatchers.Unconfined) { viewModel.selectedAddiction.collect {} }
        suspend fun await(expected: SelectedAddiction) = withTimeout(5_000) {
            while (viewModel.selectedAddiction.value != expected) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }

        await(SelectedAddiction(Addiction(id, "Example", Instant.EPOCH), hasRelapses = false))
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        await(SelectedAddiction(Addiction(id, "Example", Instant.EPOCH), hasRelapses = true))
        collecting.cancel()
    }

    private val header = "addiction,reset,start,end,days,notes\n"
    private val good = "Example,Reset #1,2020-01-01 08:00:00,2020-01-03 20:00:00,2.5,text\n"

    @Test
    fun aFileIsImportedOnce() = runBlocking {
        val csv = (header + good).toByteArray()

        assertEquals(DataResult.Imported(1, 0), import { csv.inputStream() })
        assertEquals(DataResult.Imported(0, 1), import { csv.inputStream() })

        assertEquals("text", addictions.relapses(addictions.addictions.first().single().id).first().single().note)
    }

    @Test
    fun theImportedAddictionBecomesTheSelectedOne() = runBlocking {
        settings.setLastAddictionId(addictions.addAddiction("Another example", Instant.EPOCH)!!)
        val csv = (header + good).toByteArray()

        import { csv.inputStream() }

        val imported = addictions.addictions.first().single { it.name == "Example" }
        assertEquals(imported.id, settings.lastAddictionId.first())
    }

    @Test
    fun aTooLargeFileIsAFailure() = runBlocking {
        // It never ends, so only a limited read gets to a result.
        val endless = object : InputStream() {
            override fun read() = 'a'.code
        }

        assertEquals(DataResult.ReadFailed, import { endless })
    }

    @Test
    fun anErrorInTheLastRowImportsNothing() = runBlocking {
        val csv = (header + good + "Example,Reset #2,2020-01-03 20:00:00,soon,1,\n").toByteArray()

        assertEquals(DataResult.InvalidCsv(3, CsvError.DATE), import { csv.inputStream() })

        assertTrue(addictions.addictions.first().isEmpty())
    }

    private suspend fun importSport(open: (Uri) -> InputStream?): DataResult? =
        DataViewModel(repository, addictions, settings, backups, open, { null }).resultOf { importSport(file) }

    private val sportRows = "datetime,exercise,type,weight_kg,reps,seconds\n" +
        "2020-01-01 08:00:00,Sample hold,HOLD,,,30\n"

    @Test
    fun aSportFileIsImportedOnce() = runBlocking {
        val csv = sportRows.toByteArray()

        assertEquals(DataResult.Imported(1, 0), importSport { csv.inputStream() })
        assertEquals(DataResult.Imported(0, 1), importSport { csv.inputStream() })

        assertEquals(30, repository.sets.first().single().seconds)
    }

    @Test
    fun anErrorInASportFileImportsNothing() = runBlocking {
        val csv = (sportRows + "2020-01-01 08:00:00,Sample hold,HOLD,,,long\n").toByteArray()

        assertEquals(DataResult.InvalidCsv(3, CsvError.VALUES), importSport { csv.inputStream() })
        assertEquals(DataResult.ReadFailed, importSport { null })

        assertTrue(repository.sets.first().isEmpty())
        assertTrue(repository.customExercises.first().isEmpty())
    }

    @Test
    fun aFileThatCannotBeReadIsAFailure() = runBlocking {
        assertEquals(DataResult.ReadFailed, import { throw IOException() })
        assertEquals(DataResult.ReadFailed, import { null })
        // Not UTF-8.
        assertEquals(DataResult.ReadFailed, import { (header + good).toByteArray(Charsets.UTF_16).inputStream() })
    }

    private suspend fun backupOf(name: String): ByteArray {
        val id = addictions.addAddiction(name, Instant.EPOCH)!!
        val written = ByteArrayOutputStream()
        val result = DataViewModel(repository, addictions, settings, backups, { null }, { written })
            .resultOf { exportBackup(file) }
        assertEquals(DataResult.BackupSaved, result)
        addictions.deleteAddiction(id)
        return written.toByteArray()
    }

    private fun restoring(open: (Uri) -> InputStream?) =
        DataViewModel(repository, addictions, settings, backups, open, { null })

    private suspend fun names() = addictions.addictions.first().map { it.name }

    @Test
    fun aBackupIsRestoredAtOnceOnAnEmptyApp() = runBlocking {
        val backup = backupOf("Example")
        val viewModel = restoring { backup.inputStream() }

        assertEquals(DataResult.Restored, viewModel.resultOf { importBackup(file) })

        assertNull(viewModel.toRestore)
        assertEquals(listOf("Example"), names())
    }

    @Test
    fun dataIsReplacedOnlyAfterTheAnswer() = runBlocking {
        val backup = backupOf("Example")
        addictions.addAddiction("Another example", Instant.EPOCH)
        addictions.addUrge(addictions.addictions.first().single().id, Instant.EPOCH)
        val viewModel = restoring { backup.inputStream() }

        assertNull(viewModel.resultOf { importBackup(file) })
        assertEquals(1, viewModel.toRestore?.backup?.recordCount)
        assertEquals(2, viewModel.toRestore?.inApp)
        viewModel.cancelRestore()
        assertNull(viewModel.resultOf { confirmRestore() })
        assertEquals(listOf("Another example"), names())

        viewModel.resultOf { importBackup(file) }
        assertEquals(DataResult.Restored, viewModel.resultOf { confirmRestore() })
        assertEquals(listOf("Example"), names())
    }

    @Test
    fun aRefusedOrFailedBackupKeepsTheData() = runBlocking {
        val backup = backupOf("Example")
        addictions.addAddiction("Another example", Instant.EPOCH)

        assertEquals(
            DataResult.InvalidBackup(BackupError.NOT_A_BACKUP),
            restoring { "{}".byteInputStream() }.resultOf { importBackup(file) },
        )
        assertEquals(DataResult.ReadFailed, restoring { null }.resultOf { importBackup(file) })

        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE INSERT ON addiction BEGIN SELECT RAISE(ABORT, 'refused'); END",
        )
        val viewModel = restoring { backup.inputStream() }
        viewModel.resultOf { importBackup(file) }
        assertEquals(DataResult.RestoreFailed, viewModel.resultOf { confirmRestore() })
        assertEquals(listOf("Another example"), names())
    }

    @Test
    fun aBackupThatCannotBeWrittenIsAFailure() = runBlocking {
        val viewModel = DataViewModel(repository, addictions, settings, backups, { null }, { throw IOException() })

        assertEquals(DataResult.SaveFailed, viewModel.resultOf { exportBackup(file) })
    }

    @Test
    fun settingsThatCannotBeWrittenAreNamedAfterTheDataIsRestored() = runBlocking {
        val backup = backupOf("Example")
        val broken = SettingsStore(
            object : DataStore<Preferences> {
                override val data = flowOf(emptyPreferences())

                override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = throw IOException()
            },
        )
        val backups = BackupRepository(database.backupDao(), emptyList(), broken)
        val viewModel =
            DataViewModel(repository, addictions, broken, backups, { backup.inputStream() }, { null })

        assertEquals(DataResult.SettingsNotRestored, viewModel.resultOf { importBackup(file) })
        assertEquals(listOf("Example"), names())
    }

    @Test
    fun aBackupThatCouldNotBeRestoredIsNotSaved() = runBlocking {
        var opened = false
        fun saving(maxBytes: Int) = DataViewModel(
            repository,
            addictions,
            settings,
            backups,
            { null },
            { ByteArrayOutputStream().also { opened = true } },
            maxBytes,
        )
        addictions.addAddiction("Example", Instant.EPOCH)
        assertEquals(DataResult.SaveFailed, saving(maxBytes = 100).resultOf { exportBackup(file) })

        repository.addSet(WorkoutSet(exerciseId = "unknown", at = Instant.EPOCH, seconds = 30))
        assertEquals(DataResult.SaveFailed, saving(MAX_BACKUP_BYTES).resultOf { exportBackup(file) })
        assertFalse(opened)
    }

    @Test
    fun aBackupMayBeLargerThanACsvFile() = runBlocking {
        val backup = backupOf("Example") + ByteArray(MAX_IMPORT_BYTES) { ' '.code.toByte() }

        assertEquals(DataResult.Restored, restoring { backup.inputStream() }.resultOf { importBackup(file) })
    }

    @Test
    fun dataThatCannotBeReadIsAFailedBackup() = runBlocking {
        addictions.addAddiction("Example", Instant.EPOCH)
        database.openHelper.writableDatabase.execSQL("DROP TABLE urge")
        val viewModel = DataViewModel(repository, addictions, settings, backups, { null }, { ByteArrayOutputStream() })

        assertEquals(DataResult.SaveFailed, viewModel.resultOf { exportBackup(file) })
    }

    @Test
    fun aPresetIsExportedInTheLanguageOfTheAppAndReadBackInAnother() = runBlocking {
        val id = addictions.addAddiction("Alcohol", Instant.EPOCH)!!
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        settings.setLastAddictionId(addictions.addAddiction("Example", Instant.EPOCH)!!)
        val written = ByteArrayOutputStream()
        val viewModel = DataViewModel(repository, addictions, settings, backups, { null }, { written })
        settings.setLastAddictionId(id)

        viewModel.resultOf { exportAddiction(id, file, "uk", BuiltinTrigger.entries.associateWith { it.name }) }

        assertTrue(written.toString("UTF-8").lines()[1].startsWith("Алкоголь,"))
        settings.setLastAddictionId(addictions.findAddiction("Example")!!)
        assertEquals(DataResult.Imported(0, 1), import { written.toByteArray().inputStream() })
        assertEquals(2, addictions.addictions.first().size)
        assertEquals(id, settings.lastAddictionId.first())
    }

    @Test
    fun theNameOfAFileHasTheTimeInPlainDigits() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG-u-nu-arab"))
            val time = LocalDateTime.of(2026, 1, 2, 3, 4, 5)
            assertEquals("hoot-2026-01-02-0304.json", datedName("hoot", "json", time))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun aPresetBesideACustomAddictionOfItsNameIsReadBackIntoItself() = runBlocking {
        // Both are there only after an update that found two of the same name.
        database.openHelper.writableDatabase.run {
            execSQL("INSERT INTO addiction VALUES (1, 'Алкоголь', 0, 'ALCOHOL', NULL)")
            execSQL("INSERT INTO addiction VALUES (2, 'Alcohol', 0, NULL, NULL)")
        }
        for (id in 1L..2L) {
            addictions.addRelapse(id, Instant.parse("2020-01-0${id}T08:00:00Z"))
            for (language in listOf("en", "uk")) {
                settings.setLastAddictionId(id)
                val written = ByteArrayOutputStream()
                DataViewModel(repository, addictions, settings, backups, { null }, { written })
                    .resultOf { exportAddiction(id, file, language, BuiltinTrigger.entries.associateWith { it.name }) }

                assertEquals(DataResult.Imported(0, 1), import { written.toByteArray().inputStream() })
                assertEquals(id, settings.lastAddictionId.first())
            }
        }
    }
}
