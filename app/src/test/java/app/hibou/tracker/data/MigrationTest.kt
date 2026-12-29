package app.hibou.tracker.data

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import app.hibou.tracker.data.db.AppDatabase
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        context.getDatabasePath("app.db"),
        AndroidSQLiteDriver(),
        AppDatabase::class,
    )

    private val at = Instant.parse("2020-01-01T08:00:00Z")

    private fun createVersion1() = helper.createDatabase(1).use {
        it.execSQL("INSERT INTO custom_exercise VALUES ('custom:sample', 'Sample pull', 'BODYWEIGHT_REPS')")
        it.execSQL("INSERT INTO custom_exercise_zone VALUES ('custom:sample', 'LATS', 'PRIMARY')")
        it.execSQL("INSERT INTO custom_exercise_zone VALUES ('custom:sample', 'BICEPS', 'SECONDARY')")
        it.execSQL("INSERT INTO workout_set VALUES (3, 'bench_press', ${at.epochSecond}, 62.5, 8, NULL)")
        it.execSQL("INSERT INTO workout_set VALUES (4, 'plank', ${at.epochSecond + 60}, NULL, NULL, 45)")
        it.execSQL("INSERT INTO workout_set VALUES (7, 'custom:sample', ${at.epochSecond + 120}, NULL, 5, NULL)")
    }

    @Test
    fun migratedSchemaIsVersion2() {
        createVersion1()

        helper.runMigrationsAndValidate(2).close()
    }

    @Test
    fun setsAndCustomExercisesSurviveTheUpdate() = runBlocking {
        createVersion1()

        val database = AppDatabase.open(context)
        try {
            val sport = SportRepository(database.sportDao(), emptyList())
            assertEquals(
                listOf(
                    WorkoutSet(3, "bench_press", at, weightKg = 62.5, reps = 8),
                    WorkoutSet(4, "plank", at.plusSeconds(60), seconds = 45),
                    WorkoutSet(7, "custom:sample", at.plusSeconds(120), reps = 5),
                ),
                sport.sets.first(),
            )
            assertEquals(
                listOf(
                    Exercise(
                        "custom:sample",
                        "Sample pull",
                        "Sample pull",
                        ExerciseType.BODYWEIGHT_REPS,
                        mapOf(MuscleZone.LATS to Involvement.PRIMARY, MuscleZone.BICEPS to Involvement.SECONDARY),
                    ),
                ),
                sport.customExercises.first(),
            )
            assertNotNull(AddictionRepository(database.addictionDao()).addAddiction("Example", at))
        } finally {
            database.close()
        }
    }
}
