package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import app.hibou.tracker.data.transfer.SportCsvRow
import app.hibou.tracker.domain.sport.Exercise
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.newCustomId
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

@Dao
interface SportDao {
    @Query("SELECT * FROM workout_set ORDER BY at, id")
    fun sets(): Flow<List<WorkoutSetEntity>>

    /**
     * The sets since [from], and further back if need be for the whole day of the last set before [before]:
     * a day is at most 26 hours long, 93600 s.
     */
    @Query(
        "SELECT * FROM workout_set WHERE at >= " +
            "MIN(:from, IFNULL((SELECT MAX(at) FROM workout_set WHERE at < :before) - 93600, :from)) " +
            "ORDER BY at, id",
    )
    fun setsSince(from: Instant, before: Instant): Flow<List<WorkoutSetEntity>>

    @Insert
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Update
    suspend fun updateSet(set: WorkoutSetEntity)

    /** All of them or none. */
    @Delete
    suspend fun deleteSets(sets: List<WorkoutSetEntity>)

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
    suspend fun insertSetsIf(sets: List<WorkoutSetEntity>, allowed: (WorkoutSetEntity, ExerciseType?) -> Boolean) {
        sets.forEach { if (allowed(it, customType(it.exerciseId))) insertSet(it) }
    }

    @Query("SELECT EXISTS(SELECT 1 FROM workout_set WHERE exercise_id = :exerciseId)")
    suspend fun hasSets(exerciseId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM custom_exercise_zone WHERE exercise_id = :exerciseId)")
    suspend fun hasZones(exerciseId: String): Boolean

    @Query("SELECT * FROM custom_exercise WHERE id = :exerciseId")
    suspend fun customExercise(exerciseId: String): CustomExerciseEntity?

    @Update
    suspend fun updateExercise(exercise: CustomExerciseEntity)

    @Query("DELETE FROM custom_exercise_zone WHERE exercise_id = :exerciseId")
    suspend fun deleteZones(exerciseId: String)

    /** The check is in the same transaction, so no set can slip in between. */
    @Transaction
    suspend fun updateExerciseIfAllowed(
        exercise: CustomExerciseEntity,
        zones: List<CustomExerciseZoneEntity>,
    ): Boolean {
        val old = customExercise(exercise.id) ?: return false
        if (hasSets(exercise.id) && (hasZones(exercise.id) || exercise != old)) return false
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

    @Query("SELECT * FROM workout_set")
    suspend fun setList(): List<WorkoutSetEntity>

    @Query("SELECT * FROM custom_exercise")
    suspend fun customExerciseList(): List<CustomExerciseEntity>

    @Insert
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    /** A set with the exercise, local time and values of another one is skipped. */
    @Transaction
    suspend fun importSets(rows: List<SportCsvRow>, catalog: List<Exercise>, zone: ZoneId): ImportCount {
        val named = catalog.flatMap { listOf((it.nameUk to it.type) to it.id, (it.nameEn to it.type) to it.id) } +
            customExerciseList().map { (it.name to it.type) to it.id }
        // Nothing keeps two exercises from having the same name and type.
        val idsByName = named.groupByTo(mutableMapOf(), { it.first }, { it.second })
        val known = setList().mapTo(mutableSetOf()) { it.key(zone) }
        val new = mutableListOf<WorkoutSetEntity>()
        for (row in rows) {
            val ids = idsByName.getOrPut(row.exercise to row.type) {
                val id = newCustomId()
                insertExercise(CustomExerciseEntity(id, row.exercise, row.type))
                mutableListOf(id)
            }
            val set = with(row.set) { WorkoutSetEntity(0, ids.first(), at, weightKg, reps, seconds) }
            if (ids.any { set.copy(exerciseId = it).key(zone) in known }) continue
            known += set.key(zone)
            new += set
        }
        insertSets(new)
        return ImportCount(new.size, rows.size - new.size)
    }
}

/** Equal for sets that a file shows the same. */
private fun WorkoutSetEntity.key(zone: ZoneId): Pair<WorkoutSetEntity, LocalDateTime> =
    copy(id = 0, at = Instant.EPOCH) to at.atZone(zone).toLocalDateTime()
