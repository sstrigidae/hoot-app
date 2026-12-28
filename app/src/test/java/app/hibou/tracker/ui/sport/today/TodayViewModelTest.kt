package app.hibou.tracker.ui.sport.today

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class TodayViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val scope = CoroutineScope(Dispatchers.Unconfined)

    private fun at(time: String): Instant =
        LocalDateTime.parse(time).atZone(ZoneId.systemDefault()).toInstant()

    private var now = at("2020-01-02T03:59:00")
    private val viewModel = TodayViewModel(repository) { now }

    @After
    fun close() {
        scope.cancel()
        database.close()
    }

    private fun waitForWorkouts(count: Int) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (viewModel.data.value?.workouts?.size == count) return
            Thread.sleep(10)
        }
        assertEquals(count, viewModel.data.value?.workouts?.size)
    }

    @Test
    fun refreshAfterFourStartsANewDay() {
        runBlocking { repository.addSet(WorkoutSet(exerciseId = "sample", at = at("2020-01-02T03:00:00"), reps = 8)) }
        viewModel.data.launchIn(scope)
        waitForWorkouts(1)

        now = at("2020-01-02T04:00:00")
        viewModel.refresh()

        waitForWorkouts(0)
    }
}
