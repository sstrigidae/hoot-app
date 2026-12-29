package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.hibou.tracker.domain.addiction.BuiltinTrigger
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

    /** Its relapses, urges and triggers go with it by the cascade. */
    @Query("DELETE FROM addiction WHERE id = :id")
    suspend fun deleteAddiction(id: Long)
}
