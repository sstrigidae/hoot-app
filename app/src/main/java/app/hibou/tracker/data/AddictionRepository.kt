package app.hibou.tracker.data

import app.hibou.tracker.data.db.AddictionDao
import app.hibou.tracker.data.db.AddictionEntity
import app.hibou.tracker.data.db.RelapseEntity
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.Trigger
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AddictionRepository(private val dao: AddictionDao) {
    val addictions: Flow<List<Addiction>> = dao.addictions().map { rows ->
        rows.map { Addiction(it.id, it.name, it.startAt) }
    }

    fun triggers(addictionId: Long): Flow<List<Trigger>> = dao.triggers(addictionId).map { rows ->
        rows.map { Trigger(it.id, it.builtin, it.name, it.hidden) }
    }

    fun relapses(addictionId: Long): Flow<List<Relapse>> = dao.relapses(addictionId).map { rows ->
        rows.map { Relapse(it.id, it.at, it.note) }
    }

    /** Adds the starting triggers too. Returns null and changes nothing if the name is taken. */
    suspend fun addAddiction(name: String, startAt: Instant): Long? =
        dao.insertAddictionWithTriggers(AddictionEntity(0, name, startAt)).takeIf { it != -1L }

    /** Returns null and changes nothing if there is already a relapse at that second. */
    suspend fun addRelapse(addictionId: Long, at: Instant): Long? =
        dao.insertRelapse(RelapseEntity(0, addictionId, at, null)).takeIf { it != -1L }

    /** Sets the time, the text and the triggers. The time must already be checked. */
    suspend fun updateRelapse(id: Long, at: Instant, note: String?, triggerIds: Set<Long>) =
        dao.updateRelapseWithTriggers(id, at, note, triggerIds)

    suspend fun deleteAddiction(id: Long) = dao.deleteAddiction(id)
}
