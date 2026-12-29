package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.triggerNameError
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface AddictionDao {
    @Query("SELECT * FROM addiction ORDER BY id")
    fun addictions(): Flow<List<AddictionEntity>>

    @Query("SELECT * FROM `trigger` WHERE addiction_id = :addictionId ORDER BY id")
    fun triggers(addictionId: Long): Flow<List<TriggerEntity>>

    @Query("SELECT * FROM relapse WHERE addiction_id = :addictionId ORDER BY at")
    fun relapses(addictionId: Long): Flow<List<RelapseEntity>>

    /** Returns -1 if the name is taken. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAddiction(addiction: AddictionEntity): Long

    @Insert
    suspend fun insertTriggers(triggers: List<TriggerEntity>)

    /** Returns -1, like [insertAddiction]. */
    @Transaction
    suspend fun insertAddictionWithTriggers(addiction: AddictionEntity): Long {
        val id = insertAddiction(addiction)
        if (id != -1L) insertTriggers(BuiltinTrigger.entries.map { TriggerEntity(0, id, it, null, hidden = false) })
        return id
    }

    /** Returns -1 if the addiction already has a relapse at that time. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRelapse(relapse: RelapseEntity): Long

    @Query("UPDATE relapse SET at = :at, note = :note WHERE id = :id")
    suspend fun updateRelapse(id: Long, at: Instant, note: String?)

    @Query("DELETE FROM relapse_trigger WHERE relapse_id = :relapseId")
    suspend fun deleteRelapseTriggers(relapseId: Long)

    @Insert
    suspend fun insertRelapseTriggers(rows: List<RelapseTriggerEntity>)

    @Transaction
    suspend fun updateRelapseWithTriggers(id: Long, at: Instant, note: String?, triggerIds: Set<Long>) {
        updateRelapse(id, at, note)
        deleteRelapseTriggers(id)
        insertRelapseTriggers(triggerIds.map { RelapseTriggerEntity(id, it) })
    }

    /** Its triggers go with it by the cascade. */
    @Query("DELETE FROM relapse WHERE id = :id")
    suspend fun deleteRelapse(id: Long)

    @Query("SELECT * FROM urge WHERE addiction_id = :addictionId ORDER BY at")
    fun urges(addictionId: Long): Flow<List<UrgeEntity>>

    @Query(
        "SELECT relapse_trigger.* FROM relapse_trigger JOIN relapse ON relapse.id = relapse_id " +
            "WHERE addiction_id = :addictionId",
    )
    fun relapseTriggersOfAddiction(addictionId: Long): Flow<List<RelapseTriggerEntity>>

    @Insert
    suspend fun insertUrge(urge: UrgeEntity): Long

    @Query("SELECT * FROM urge WHERE id = :id")
    fun urge(id: Long): Flow<UrgeEntity?>

    @Query("SELECT * FROM urge WHERE id = :id AND outcome IS NULL")
    suspend fun unansweredUrge(id: Long): UrgeEntity?

    @Query("UPDATE urge SET trigger_id = :triggerId WHERE id = :id")
    suspend fun setUrgeTrigger(id: Long, triggerId: Long?)

    @Query("UPDATE urge SET outcome = :outcome WHERE id = :id AND outcome IS NULL")
    suspend fun answerUrge(id: Long, outcome: UrgeOutcome)

    @Query("DELETE FROM urge WHERE id = :id")
    suspend fun deleteUrge(id: Long)

    /** Returns the deleted urge, or null and deletes nothing if it already has an answer. */
    @Transaction
    suspend fun deleteUnansweredUrge(id: Long): UrgeEntity? = unansweredUrge(id)?.also { deleteUrge(id) }

    /**
     * Saves the relapse with the trigger of the urge and answers the urge. Returns -1 and changes nothing if
     * the urge is answered or gone, or there is already a relapse at that time.
     */
    @Transaction
    suspend fun insertRelapseOfUrge(urgeId: Long, at: Instant): Long {
        val urge = unansweredUrge(urgeId) ?: return -1
        val id = insertRelapse(RelapseEntity(0, urge.addictionId, at, null))
        if (id != -1L) {
            answerUrge(urgeId, UrgeOutcome.RELAPSED)
            urge.triggerId?.let { insertRelapseTriggers(listOf(RelapseTriggerEntity(id, it))) }
        }
        return id
    }

    @Query("SELECT trigger_id FROM relapse_trigger WHERE relapse_id = :relapseId")
    fun relapseTriggers(relapseId: Long): Flow<List<Long>>

    /** Returns 0 and changes nothing if the name is taken. */
    @Query("UPDATE OR IGNORE addiction SET name = :name WHERE id = :id")
    suspend fun renameAddiction(id: Long, name: String): Int

    @Query("SELECT * FROM `trigger` WHERE addiction_id = :addictionId")
    suspend fun triggerList(addictionId: Long): List<TriggerEntity>

    @Query("UPDATE `trigger` SET name = :name WHERE id = :id")
    suspend fun renameTrigger(id: Long, name: String)

    @Query("UPDATE `trigger` SET hidden = :hidden WHERE id = :id")
    suspend fun setTriggerHidden(id: Long, hidden: Boolean)

    /**
     * A null [id] adds a new trigger. Returns why the name is refused. A trigger saved under the name it is
     * shown with stays as it is, so a starting one keeps following the language.
     */
    @Transaction
    suspend fun saveTrigger(
        addictionId: Long,
        id: Long?,
        name: String,
        builtinNames: Map<BuiltinTrigger, String>,
    ): TriggerNameError? {
        fun shown(trigger: TriggerEntity) = trigger.name ?: builtinNames.getValue(trigger.builtin!!)

        val triggers = triggerList(addictionId)
        val current = triggers.find { it.id == id }
        if (id != null && (current == null || shown(current) == name)) return null
        val error = triggerNameError(name, triggers.filter { it.id != id }.map(::shown))
        if (error == null) {
            if (id == null) {
                insertTriggers(listOf(TriggerEntity(0, addictionId, null, name, hidden = false)))
            } else {
                renameTrigger(id, name)
            }
        }
        return error
    }

    /** Its relapses, urges and triggers go with it by the cascade. */
    @Query("DELETE FROM addiction WHERE id = :id")
    suspend fun deleteAddiction(id: Long)
}
