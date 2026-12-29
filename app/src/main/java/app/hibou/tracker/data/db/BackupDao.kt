package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** All rows of the database. */
data class AllRows(
    val exercises: List<CustomExerciseEntity>,
    val zones: List<CustomExerciseZoneEntity>,
    val sets: List<WorkoutSetEntity>,
    val addictions: List<AddictionEntity>,
    val triggers: List<TriggerEntity>,
    val relapses: List<RelapseEntity>,
    val relapseTriggers: List<RelapseTriggerEntity>,
    val urges: List<UrgeEntity>,
    val urgeTriggers: List<UrgeTriggerEntity>,
)

@Dao
interface BackupDao {
    /** The same records as those counted in a file. */
    @Query(
        "SELECT (SELECT COUNT(*) FROM custom_exercise) + (SELECT COUNT(*) FROM workout_set) + " +
            "(SELECT COUNT(*) FROM addiction) + (SELECT COUNT(*) FROM relapse) + (SELECT COUNT(*) FROM urge)",
    )
    fun recordCount(): Flow<Int>

    @Query("SELECT * FROM custom_exercise ORDER BY rowid")
    suspend fun exercises(): List<CustomExerciseEntity>

    @Query("SELECT * FROM custom_exercise_zone ORDER BY rowid")
    suspend fun zones(): List<CustomExerciseZoneEntity>

    @Query("SELECT * FROM workout_set ORDER BY id")
    suspend fun sets(): List<WorkoutSetEntity>

    @Query("SELECT * FROM addiction ORDER BY id")
    suspend fun addictions(): List<AddictionEntity>

    @Query("SELECT * FROM `trigger` ORDER BY id")
    suspend fun triggers(): List<TriggerEntity>

    @Query("SELECT * FROM relapse ORDER BY id")
    suspend fun relapses(): List<RelapseEntity>

    @Query("SELECT * FROM relapse_trigger ORDER BY relapse_id, trigger_id")
    suspend fun relapseTriggers(): List<RelapseTriggerEntity>

    @Query("SELECT * FROM urge ORDER BY id")
    suspend fun urges(): List<UrgeEntity>

    @Query("SELECT * FROM urge_trigger ORDER BY urge_id, trigger_id")
    suspend fun urgeTriggers(): List<UrgeTriggerEntity>

    /** In one transaction, so the tables belong together. */
    @Transaction
    suspend fun read() = AllRows(
        exercises(), zones(), sets(), addictions(), triggers(), relapses(), relapseTriggers(), urges(),
        urgeTriggers(),
    )

    @Query("DELETE FROM workout_set")
    suspend fun deleteSets()

    /** The zones go with them by the cascade. */
    @Query("DELETE FROM custom_exercise")
    suspend fun deleteExercises()

    /** The relapses, urges and triggers go with them by the cascade. */
    @Query("DELETE FROM addiction")
    suspend fun deleteAddictions()

    @Insert
    suspend fun insertExercises(rows: List<CustomExerciseEntity>)

    @Insert
    suspend fun insertZones(rows: List<CustomExerciseZoneEntity>)

    @Insert
    suspend fun insertSets(rows: List<WorkoutSetEntity>)

    @Insert
    suspend fun insertAddictions(rows: List<AddictionEntity>)

    @Insert
    suspend fun insertTriggers(rows: List<TriggerEntity>)

    @Insert
    suspend fun insertRelapses(rows: List<RelapseEntity>)

    @Insert
    suspend fun insertRelapseTriggers(rows: List<RelapseTriggerEntity>)

    @Insert
    suspend fun insertUrges(rows: List<UrgeEntity>)

    @Insert
    suspend fun insertUrgeTriggers(rows: List<UrgeTriggerEntity>)

    @Query(ANSWER_OLD_URGES)
    suspend fun answerOldUrges()

    /** All or nothing. With [oldUrges] their outcomes are found as in the update of the database. */
    @Transaction
    suspend fun replace(rows: AllRows, oldUrges: Boolean) {
        deleteSets()
        deleteExercises()
        deleteAddictions()
        insertExercises(rows.exercises)
        insertZones(rows.zones)
        insertSets(rows.sets)
        insertAddictions(rows.addictions)
        insertTriggers(rows.triggers)
        insertRelapses(rows.relapses)
        insertRelapseTriggers(rows.relapseTriggers)
        insertUrges(rows.urges)
        insertUrgeTriggers(rows.urgeTriggers)
        if (oldUrges) answerOldUrges()
    }
}
