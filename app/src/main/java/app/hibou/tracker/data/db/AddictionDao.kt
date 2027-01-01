package app.hibou.tracker.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import app.hibou.tracker.data.transfer.AddictionCsvRow
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.COMMON_TRIGGERS
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.isUrgeOpen
import app.hibou.tracker.domain.addiction.newTriggers
import app.hibou.tracker.domain.addiction.ownTriggers
import app.hibou.tracker.domain.addiction.presetNamed
import app.hibou.tracker.domain.addiction.sameTrigger
import app.hibou.tracker.domain.addiction.triggerNameError
import app.hibou.tracker.domain.addiction.triggerNames
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

/** How many rows of a file became relapses, and how many were already there. */
data class ImportCount(val added: Int, val skipped: Int)

@Dao
interface AddictionDao {
    @Query("SELECT * FROM addiction ORDER BY id")
    fun addictions(): Flow<List<AddictionEntity>>

    @Query("SELECT * FROM `trigger` WHERE addiction_id = :addictionId ORDER BY id")
    fun triggers(addictionId: Long): Flow<List<TriggerEntity>>

    @Query("SELECT * FROM relapse WHERE addiction_id = :addictionId ORDER BY at")
    fun relapses(addictionId: Long): Flow<List<RelapseEntity>>

    @Query("SELECT at FROM relapse")
    fun relapseTimes(): Flow<List<Instant>>

    /** Returns -1 if the name is taken. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAddiction(addiction: AddictionEntity): Long

    @Insert
    suspend fun insertTriggers(triggers: List<TriggerEntity>)

    @Insert
    suspend fun insertTrigger(trigger: TriggerEntity): Long

    /** Returns -1 if [findAddiction] finds the name. */
    @Transaction
    suspend fun insertAddictionWithTriggers(addiction: AddictionEntity): Long {
        if (findAddiction(addiction.name) != null) return -1
        val id = insertAddiction(addiction)
        if (id != -1L) {
            val same = sameTrigger(addiction.preset)
            val triggers = COMMON_TRIGGERS + ownTriggers(addiction.preset)
            insertTriggers(triggers.map { TriggerEntity(0, id, it, null, hidden = it == same) })
        }
        return id
    }

    /** Returns -1 if the addiction already has a relapse at that time. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRelapse(relapse: RelapseEntity): Long

    /** A relapse after the open urge answers it. Returns -1 like [insertRelapse]. */
    @Transaction
    suspend fun insertRelapseAndAnswer(relapse: RelapseEntity, now: Instant): Long {
        val id = insertRelapse(relapse)
        val urge = findLatestUrge(relapse.addictionId)
        if (id != -1L && urge != null && relapse.at >= urge.at && isUrgeOpen(urge.at, urge.outcome, now)) {
            setUrgeOutcome(urge.id, UrgeOutcome.RELAPSED)
        }
        return id
    }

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

    @Transaction
    @Query("SELECT * FROM urge WHERE addiction_id = :addictionId ORDER BY at")
    fun urges(addictionId: Long): Flow<List<UrgeWithTriggers>>

    @Query(
        "SELECT relapse_trigger.* FROM relapse_trigger JOIN relapse ON relapse.id = relapse_id " +
            "WHERE addiction_id = :addictionId",
    )
    fun relapseTriggersOfAddiction(addictionId: Long): Flow<List<RelapseTriggerEntity>>

    @Insert
    suspend fun insertUrge(urge: UrgeEntity): Long

    @Insert
    suspend fun insertUrgeTriggers(rows: List<UrgeTriggerEntity>)

    @Transaction
    suspend fun insertUrgeWithTriggers(urge: UrgeEntity, triggerIds: Set<Long>) {
        val id = insertUrge(urge)
        insertUrgeTriggers(triggerIds.map { UrgeTriggerEntity(id, it) })
    }

    @Transaction
    @Query("SELECT * FROM urge WHERE id = :id")
    fun urge(id: Long): Flow<UrgeWithTriggers?>

    @Transaction
    @Query("SELECT * FROM urge WHERE addiction_id = :addictionId ORDER BY at DESC, id DESC LIMIT 1")
    fun latestUrge(addictionId: Long): Flow<UrgeWithTriggers?>

    @Query("SELECT * FROM urge WHERE addiction_id = :addictionId ORDER BY at DESC, id DESC LIMIT 1")
    suspend fun findLatestUrge(addictionId: Long): UrgeEntity?

    @Query("UPDATE urge SET outcome = :outcome WHERE id = :id")
    suspend fun setUrgeOutcome(id: Long, outcome: UrgeOutcome)

    /** Does nothing if there is an answer already. */
    @Query("UPDATE urge SET outcome = 'RESISTED' WHERE id = :id AND outcome IS NULL")
    suspend fun setUrgePassed(id: Long)

    @Transaction
    @Query("SELECT * FROM urge WHERE id = :id")
    suspend fun findUrge(id: Long): UrgeWithTriggers?

    /** Returns how many rows were deleted. */
    @Query("DELETE FROM urge_trigger WHERE urge_id = :urgeId AND trigger_id = :triggerId")
    suspend fun deleteUrgeTrigger(urgeId: Long, triggerId: Long): Int

    /** Adds the trigger to the urge or takes it back. Does nothing if the urge is gone. */
    @Transaction
    suspend fun toggleUrgeTrigger(urgeId: Long, triggerId: Long) {
        if (findUrge(urgeId) != null && deleteUrgeTrigger(urgeId, triggerId) == 0) {
            insertUrgeTriggers(listOf(UrgeTriggerEntity(urgeId, triggerId)))
        }
    }

    /** Returns how many rows were changed. */
    @Query("UPDATE urge SET at = :at, outcome = :outcome WHERE id = :id")
    suspend fun updateUrge(id: Long, at: Instant, outcome: UrgeOutcome?): Int

    @Query("DELETE FROM urge_trigger WHERE urge_id = :urgeId")
    suspend fun deleteUrgeTriggers(urgeId: Long)

    /** Does nothing if the urge is gone. */
    @Transaction
    suspend fun updateUrgeWithTriggers(id: Long, at: Instant, outcome: UrgeOutcome?, triggerIds: Set<Long>) {
        if (updateUrge(id, at, outcome) == 0) return
        deleteUrgeTriggers(id)
        insertUrgeTriggers(triggerIds.map { UrgeTriggerEntity(id, it) })
    }

    /** Its triggers go with it by the cascade. */
    @Query("DELETE FROM urge WHERE id = :id")
    suspend fun deleteUrge(id: Long)

    /** Returns the deleted urge, or null if there is none. */
    @Transaction
    suspend fun takeUrge(id: Long): UrgeWithTriggers? = findUrge(id)?.also { deleteUrge(id) }

    /**
     * Saves the relapse with the triggers of the urge, which it answers. Returns -1 and changes nothing if the urge is gone, or
     * there is already a relapse at that time.
     */
    @Transaction
    suspend fun insertRelapseOfUrge(urgeId: Long, at: Instant): Long {
        val (urge, triggerIds) = findUrge(urgeId) ?: return -1
        val id = insertRelapseAndAnswer(RelapseEntity(0, urge.addictionId, at, null), now = at)
        if (id != -1L) {
            insertRelapseTriggers(triggerIds.map { RelapseTriggerEntity(id, it) })
            setUrgeOutcome(urgeId, UrgeOutcome.RELAPSED)
        }
        return id
    }

    @Query("SELECT trigger_id FROM relapse_trigger WHERE relapse_id = :relapseId")
    fun relapseTriggers(relapseId: Long): Flow<List<Long>>

    @Query("UPDATE addiction SET name = :name, preset = :preset WHERE id = :id")
    suspend fun setAddictionName(id: Long, name: String, preset: AddictionPreset?)

    @Query("UPDATE addiction SET owl_color = :color WHERE id = :id")
    suspend fun setOwlColor(id: Long, color: PaletteColor?)

    /**
     * The new name decides whether it is a preset. Becoming one adds its missing triggers and hides the one that
     * says the same. Returns false and changes nothing if another addiction has the name.
     */
    @Transaction
    suspend fun renameAddiction(id: Long, name: String): Boolean {
        val preset = presetNamed(name)
        val all = addictionList()
        val taken = all.any {
            it.id != id && (it.name == name || (preset != null && (it.preset == preset || preset.isNamed(it.name))))
        }
        if (taken) return false
        setAddictionName(id, name, preset)
        if (preset != null && all.any { it.id == id && it.preset != preset }) addTriggersOfPreset(id, preset)
        return true
    }

    @Transaction
    suspend fun addTriggersOfPreset(addictionId: Long, preset: AddictionPreset) {
        val triggers = triggerList(addictionId)
        val names = triggers.flatMap { triggerNames(it.builtin, it.name) }
        insertTriggers(newTriggers(preset, names).map { TriggerEntity(0, addictionId, it, null, hidden = false) })
        triggers.filter { it.name == null && it.builtin == sameTrigger(preset) }
            .forEach { setTriggerHidden(it.id, true) }
    }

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
        fun shown(trigger: TriggerEntity) = trigger.shownName(builtinNames)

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

    @Query("SELECT * FROM addiction ORDER BY id")
    suspend fun addictionList(): List<AddictionEntity>

    /** The addiction with exactly this name, or else the one that is, or is named like, the same preset. */
    @Transaction
    suspend fun findAddiction(name: String): AddictionEntity? {
        val all = addictionList()
        val preset = presetNamed(name)
        return all.find { it.name == name }
            ?: preset?.let { all.find { it.preset == preset } ?: all.find { preset.isNamed(it.name) } }
    }

    @Query("UPDATE addiction SET start_at = :startAt WHERE id = :id")
    suspend fun setAddictionStart(id: Long, startAt: Instant)

    @Query("SELECT at FROM relapse WHERE addiction_id = :addictionId")
    suspend fun relapseTimeList(addictionId: Long): List<Instant>

    /**
     * Adds the checked rows of a file, all or nothing, with the addictions and triggers that are missing. A
     * relapse at the same local time as another one is skipped. An addiction can only start earlier than before.
     */
    @Transaction
    suspend fun importRelapses(
        rows: List<AddictionCsvRow>,
        zone: ZoneId,
        builtinNames: Map<BuiltinTrigger, List<String>>,
        now: Instant,
    ): ImportCount {
        var added = 0
        for ((name, ofAddiction) in rows.groupBy { it.addiction }) {
            val startAt = ofAddiction.minOf { it.start }
            val existing = findAddiction(name)
            val addictionId = existing?.id ?: insertAddictionWithTriggers(AddictionEntity(0, name, startAt, presetNamed(name)))
            if (existing != null && startAt < existing.startAt) setAddictionStart(addictionId, startAt)

            val times = relapseTimeList(addictionId).mapTo(mutableSetOf()) { it.atZone(zone).toLocalDateTime() }
            for (row in ofAddiction) {
                if (!times.add(row.end.atZone(zone).toLocalDateTime())) continue
                val id = insertRelapseAndAnswer(RelapseEntity(0, addictionId, row.end, row.note), now)
                val triggerIds = row.triggers.map { triggerIdByName(addictionId, it, builtinNames) }.distinct()
                insertRelapseTriggers(triggerIds.map { RelapseTriggerEntity(id, it) })
                added++
            }
        }
        return ImportCount(added, rows.size - added)
    }

    /** The trigger with this own name, or else the starting one named so in any language, or else a new one. */
    @Transaction
    suspend fun triggerIdByName(addictionId: Long, name: String, builtinNames: Map<BuiltinTrigger, List<String>>): Long {
        val triggers = triggerList(addictionId)
        val found = triggers.find { it.name.equals(name, ignoreCase = true) }
            ?: triggers.filter { it.name == null }
                .find { trigger -> builtinNames.getValue(trigger.builtin!!).any { it.equals(name, ignoreCase = true) } }
        return found?.id ?: insertTrigger(TriggerEntity(0, addictionId, null, name, hidden = false))
    }

    /** Its relapses, urges and triggers go with it by the cascade. */
    @Query("DELETE FROM addiction WHERE id = :id")
    suspend fun deleteAddiction(id: Long)
}

private fun TriggerEntity.shownName(builtinNames: Map<BuiltinTrigger, String>): String =
    name ?: builtinNames.getValue(builtin!!)
