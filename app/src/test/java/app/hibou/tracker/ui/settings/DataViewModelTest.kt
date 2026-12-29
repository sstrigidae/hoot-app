package app.hibou.tracker.ui.settings

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DataViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val file = Uri.parse("content://test/sport.csv")

    @After
    fun close() = database.close()

    private suspend fun export(open: (Uri) -> OutputStream?): ExportResult? {
        val viewModel = DataViewModel(repository, open)
        viewModel.exportSport(file, "en")
        withTimeout(5_000) {
            while (viewModel.exporting) {
                shadowOf(Looper.getMainLooper()).idle()
                delay(10)
            }
        }
        return viewModel.result
    }

    @Test
    fun theSetsAreWrittenToTheFile() = runBlocking {
        val zones = mapOf(MuscleZone.CORE to Involvement.PRIMARY)
        val id = repository.addCustomExercise("Sample hold", ExerciseType.HOLD, zones)
        repository.addSet(WorkoutSet(exerciseId = id, at = Instant.parse("2020-01-01T08:00:00Z"), seconds = 30))
        val written = ByteArrayOutputStream()

        assertEquals(ExportResult.SAVED, export { written })

        assertTrue(written.toString("UTF-8").endsWith(",Sample hold,HOLD,,,30\r\n"))
    }

    @Test
    fun aFileThatCannotBeWrittenIsAFailure() = runBlocking {
        assertEquals(ExportResult.FAILED, export { throw IOException() })
        assertEquals(ExportResult.FAILED, export { null })
    }
}
