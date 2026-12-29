package app.hibou.tracker.ui.sport.addset

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.data.SportRepository
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.SetField
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.dayOf
import app.hibou.tracker.domain.sport.lastSets
import app.hibou.tracker.domain.sport.progress
import app.hibou.tracker.domain.sport.records
import app.hibou.tracker.ui.sport.today.dayWorkouts
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class EditSetViewModelTest {
    private val database = AppDatabase.open(ApplicationProvider.getApplicationContext<Context>())
    private val repository = SportRepository(database.sportDao(), emptyList())
    private val at = Instant.parse("2020-01-01T08:00:00Z")
    private val exercise =
        Exercise("sample", "Приклад", "Sample", ExerciseType.HOLD, mapOf(MuscleZone.CORE to Involvement.PRIMARY))
    private val now = at + Duration.ofDays(30)
    private val viewModel = EditSetViewModel(repository) { now }

    @After
    fun close() = database.close()

    private fun passMillis(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))

    private fun add(set: WorkoutSet) = runBlocking { set.copy(id = repository.addSet(set)) }

    private fun awaitSets(expected: List<WorkoutSet>) = runBlocking {
        passMillis(0)
        withTimeout(5_000) { repository.sets.first { it == expected } }
    }

    private fun texts(seconds: String, added: String) =
        mapOf(SetField.SECONDS to seconds, SetField.ADDED_WEIGHT to added)

    @Test
    fun addedWeightIsAddedChangedAndRemovedKeepingTheTime() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))

        viewModel.save(exercise, set, texts("40", "10"))
        val weighted = set.copy(seconds = 40, weightKg = 10.0)
        awaitSets(listOf(weighted))

        viewModel.save(exercise, weighted, texts("40", "12,5"))
        val heavier = set.copy(seconds = 40, weightKg = 12.5)
        awaitSets(listOf(heavier))

        viewModel.save(exercise, heavier, texts("40", "0"))
        awaitSets(listOf(set.copy(seconds = 40)))
    }

    @Test
    fun aNewTimeMovesTheSetToItsDayForListsRecordsAndLastValues() {
        val old = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 20))
        val set = add(WorkoutSet(exerciseId = "sample", at = at + Duration.ofDays(2), seconds = 40))
        val earlier = at - Duration.ofDays(1)

        viewModel.save(exercise, set, texts("40", ""), earlier)
        val moved = set.copy(at = earlier)
        awaitSets(listOf(moved, old))

        val zone = ZoneOffset.UTC
        val sets = runBlocking { repository.sets.first() }
        fun dayValues(time: Instant) = dayWorkouts(listOf(exercise), sets, dayOf(time, zone), zone)
            .flatMap { it.exercises }.flatMap { it.sets }
        assertEquals(listOf(moved), dayValues(earlier))
        assertEquals(emptyList<WorkoutSet>(), dayValues(set.at))
        assertEquals(
            listOf(dayOf(earlier, zone), dayOf(at, zone)),
            progress(exercise.type, sets, zone).map { it.day },
        )
        assertEquals(old, lastSets(sets)["sample"])
        assertEquals(40.toBigDecimal(), records(exercise.type, sets)[SetField.SECONDS])
    }

    @Test
    fun aTimeInTheFutureIsRefused() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))

        viewModel.save(exercise, set, texts("40", ""), now.plusSeconds(1))
        passMillis(0)
        assertEquals(listOf(set), runBlocking { repository.sets.first() })

        viewModel.save(exercise, set, texts("40", ""), now)
        awaitSets(listOf(set.copy(seconds = 40, at = now)))
    }

    @Test
    fun aSetKeepsItsOwnTimeAfterTheClockIsTurnedBack() {
        val set = add(WorkoutSet(exerciseId = "sample", at = now.plusSeconds(3_600), seconds = 30))

        viewModel.save(exercise, set, texts("40", ""))

        awaitSets(listOf(set.copy(seconds = 40)))
    }

    @Test
    fun undoAfterAChangedTimeRestoresTheNewTime() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))
        viewModel.save(exercise, set, texts("30", ""), at + Duration.ofDays(1))
        val moved = set.copy(at = at + Duration.ofDays(1))
        awaitSets(listOf(moved))

        viewModel.delete(moved)
        awaitSets(emptyList())
        viewModel.undo()

        awaitSets(listOf(moved))
    }

    @Test
    fun valuesThatCannotBeSavedChangeNothing() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))

        viewModel.save(exercise, set, texts("", "10"))
        passMillis(0)

        assertEquals(listOf(set), runBlocking { repository.sets.first() })
    }

    @Test
    fun undoRestoresTheSameSet() {
        val other = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 20))
        val set = add(WorkoutSet(exerciseId = "sample", at = at.plusSeconds(60), weightKg = 7.5, seconds = 30))

        viewModel.delete(set)
        awaitSets(listOf(other))
        passMillis(4_999)
        assertEquals(listOf(set), viewModel.deleted)

        viewModel.undo()
        viewModel.undo()

        assertEquals(emptyList<WorkoutSet>(), viewModel.deleted)
        awaitSets(listOf(other, set))
    }

    @Test
    fun undoIsGoneAfterFiveSeconds() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))

        viewModel.delete(set)
        awaitSets(emptyList())
        passMillis(5_000)
        assertEquals(emptyList<WorkoutSet>(), viewModel.deleted)

        viewModel.undo()
        passMillis(0)
        assertEquals(emptyList<WorkoutSet>(), runBlocking { repository.sets.first() })
    }

    @Test
    fun undoIsGoneAfterLeavingTheScreen() {
        val set = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 30))

        viewModel.delete(set)
        awaitSets(emptyList())
        viewModel.forget()
        viewModel.undo()
        passMillis(0)

        assertEquals(emptyList<WorkoutSet>(), viewModel.deleted)
        assertEquals(emptyList<WorkoutSet>(), runBlocking { repository.sets.first() })
    }

    @Test
    fun aSecondDeletionGetsItsOwnFiveSeconds() {
        val first = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 20))
        val second = add(WorkoutSet(exerciseId = "sample", at = at.plusSeconds(60), seconds = 30))

        viewModel.delete(first)
        passMillis(4_000)
        viewModel.delete(second)
        passMillis(4_000)

        assertEquals(listOf(second), viewModel.deleted)
    }

    @Test
    fun severalSetsAreDeletedAndRestoredTogetherAndOthersStay() {
        val first = add(WorkoutSet(exerciseId = "sample", at = at, seconds = 20))
        val second = add(WorkoutSet(exerciseId = "sample", at = at + Duration.ofMinutes(5), seconds = 30))
        val earlierDay = add(WorkoutSet(exerciseId = "sample", at = at - Duration.ofDays(1), seconds = 40))

        viewModel.delete(listOf(first, second))
        awaitSets(listOf(earlierDay))

        viewModel.undo()
        awaitSets(listOf(earlierDay, first, second))
    }
}
