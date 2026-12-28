package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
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
}
