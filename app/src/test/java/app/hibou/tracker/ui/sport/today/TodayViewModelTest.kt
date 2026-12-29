package app.hibou.tracker.ui.sport.today

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.catalog.CatalogName
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import java.time.LocalDate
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
    private val catalog = listOf(
        CatalogExercise(
            id = "sample",
            type = ExerciseType.BODYWEIGHT_REPS,
            name = CatalogName(uk = "Приклад", en = "Sample"),
            zones = mapOf(MuscleZone.LATS to Involvement.PRIMARY),
        ),
    )
    private val repository = SportRepository(database.sportDao(), catalog)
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

    private fun waitForMinutes(minutes: Long) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (viewModel.data.value?.minutes == minutes) return
            Thread.sleep(10)
        }
        assertEquals(minutes, viewModel.data.value?.minutes)
    }

    private fun waitForLats(intensity: Float) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (viewModel.data.value?.intensity?.get(MuscleZone.LATS) == intensity) return
            Thread.sleep(10)
        }
        assertEquals(intensity, viewModel.data.value?.intensity?.get(MuscleZone.LATS))
    }

    @Test
    fun refreshAfterFourStartsANewDay() {
        runBlocking { repository.addSet(WorkoutSet(exerciseId = "sample", at = at("2020-01-02T03:00:00"), reps = 8)) }
        viewModel.data.launchIn(scope)
        waitForWorkouts(1)
        val row = viewModel.data.value!!.workouts.single().exercises.single()
        assertEquals("sample", row.exercise.id)
        assertEquals(listOf(8), row.sets.map { it.reps })

        now = at("2020-01-02T04:00:00")
        viewModel.refresh()

        waitForWorkouts(0)
        assertEquals(LocalDate.of(2020, 1, 1), viewModel.data.value!!.past!!.date)
    }

    @Test
    fun theMapShowsSevenDaysUntilAnotherPeriodIsSelected() {
        runBlocking { repository.addSet(WorkoutSet(exerciseId = "sample", at = at("2019-12-31T12:00:00"), reps = 8)) }
        viewModel.data.launchIn(scope)
        waitForLats(1f)
        assertEquals(7, viewModel.data.value!!.period)

        viewModel.selectPeriod(1)

        waitForLats(0f)
        assertEquals(1, viewModel.data.value!!.period)
    }

    @Test
    fun deletingASetUpdatesTheListAndDuration() {
        val first = WorkoutSet(exerciseId = "sample", at = at("2020-01-02T03:00:00"), reps = 8)
        val last = first.copy(at = at("2020-01-02T03:10:00"), reps = 6)
        val lastId = runBlocking {
            repository.addSet(first)
            repository.addSet(last)
        }
        viewModel.data.launchIn(scope)
        waitForMinutes(13)

        runBlocking { repository.deleteSets(listOf(last.copy(id = lastId))) }

        waitForMinutes(3)
        assertEquals(listOf(8), viewModel.data.value!!.workouts.single().exercises.single().sets.map { it.reps })
    }
}
