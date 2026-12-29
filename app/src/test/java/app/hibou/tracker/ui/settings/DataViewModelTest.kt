package app.hibou.tracker.ui.settings

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.AddictionRepository
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.CsvError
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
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

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private suspend fun export(open: (Uri) -> OutputStream?): DataResult? =
        DataViewModel(repository, addictions, settings, { null }, open).resultOf { exportSport(file, "en") }

    private suspend fun import(open: (Uri) -> InputStream?): DataResult? =
        DataViewModel(repository, addictions, settings, open, { null }).resultOf {
            importAddiction(file, BuiltinTrigger.entries.associateWith { it.name })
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
    fun theSelectedAddictionIsWrittenToTheFile() = runBlocking {
        val other = addictions.addAddiction("Another example", Instant.EPOCH)!!
        addictions.addRelapse(other, Instant.parse("2020-01-01T08:00:00Z"))
        val id = addictions.addAddiction("Example", Instant.EPOCH)!!
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        settings.setLastAddictionId(id)
        val written = ByteArrayOutputStream()

        val result = DataViewModel(repository, addictions, settings, { null }, { written })
            .resultOf { exportAddiction(file, BuiltinTrigger.entries.associateWith { it.name }) }

        assertEquals(DataResult.Saved, result)
        val rows = written.toString("UTF-8").trim().lines().drop(1)
        assertEquals("Example", rows.single().substringBefore(','))
    }

    @Test
    fun theExportNamesTheSelectedAddictionAndNeedsARelapse() = runBlocking {
        addictions.addAddiction("Another example", Instant.EPOCH)
        val id = addictions.addAddiction("Example", Instant.EPOCH)!!
        settings.setLastAddictionId(id)
        val viewModel = DataViewModel(repository, addictions, settings, { null }, { null })
        val collecting = launch(Dispatchers.Unconfined) { viewModel.selectedAddiction.collect {} }
        suspend fun await(expected: SelectedAddiction) = withTimeout(5_000) {
            while (viewModel.selectedAddiction.value != expected) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }

        await(SelectedAddiction("Example", hasRelapses = false))
        addictions.addRelapse(id, Instant.parse("2020-01-02T08:00:00Z"))
        await(SelectedAddiction("Example", hasRelapses = true))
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
        DataViewModel(repository, addictions, settings, open, { null }).resultOf { importSport(file) }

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
}
