package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.hibou.tracker.domain.sport.ExerciseType
import kotlinx.coroutines.flow.Flow

@Dao
interface SportDao {
    @Query("SELECT * FROM workout_set ORDER BY at, id")
    fun sets(): Flow<List<WorkoutSetEntity>>

    @Insert
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    @Delete
    suspend fun deleteSet(set: WorkoutSetEntity)

    @Transaction
    @Query("SELECT * FROM custom_exercise")
    fun customExercises(): Flow<List<CustomExerciseWithZones>>

    @Insert
    suspend fun insertExercise(exercise: CustomExerciseEntity)

    @Insert
    suspend fun insertZones(zones: List<CustomExerciseZoneEntity>)

    @Transaction
    suspend fun insertExerciseWithZones(exercise: CustomExerciseEntity, zones: List<CustomExerciseZoneEntity>) {
        insertExercise(exercise)
        insertZones(zones)
    }

    @Query("SELECT type FROM custom_exercise WHERE id = :exerciseId")
    suspend fun customType(exerciseId: String): ExerciseType?

    @Transaction
    suspend fun insertSetIf(set: WorkoutSetEntity, allowed: (ExerciseType?) -> Boolean) {
        if (allowed(customType(set.exerciseId))) insertSet(set)
    }

    @Query("SELECT EXISTS(SELECT 1 FROM workout_set WHERE exercise_id = :exerciseId)")
    suspend fun hasSets(exerciseId: String): Boolean

    @Update
    suspend fun updateExercise(exercise: CustomExerciseEntity)

    @Query("DELETE FROM custom_exercise_zone WHERE exercise_id = :exerciseId")
    suspend fun deleteZones(exerciseId: String)

    /** The check is in the same transaction, so no set can slip in between. */
    @Transaction
    suspend fun updateExerciseWithoutSets(
        exercise: CustomExerciseEntity,
        zones: List<CustomExerciseZoneEntity>,
    ): Boolean {
        if (customType(exercise.id) == null || hasSets(exercise.id)) return false
        updateExercise(exercise)
        deleteZones(exercise.id)
        insertZones(zones)
        return true
    }

    @Query("DELETE FROM workout_set WHERE exercise_id = :exerciseId")
    suspend fun deleteSetsOf(exerciseId: String)

    /** Its zones go with it by the cascade. */
    @Query("DELETE FROM custom_exercise WHERE id = :exerciseId")
    suspend fun deleteExercise(exerciseId: String)

    @Transaction
    suspend fun deleteExerciseWithSets(exerciseId: String) {
        deleteSetsOf(exerciseId)
        deleteExercise(exerciseId)
    }
}
