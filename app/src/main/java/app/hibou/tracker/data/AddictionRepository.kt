package app.hibou.tracker.data

import app.hibou.tracker.data.db.AddictionDao
import app.hibou.tracker.data.db.AddictionEntity
import app.hibou.tracker.data.db.ImportCount
import app.hibou.tracker.data.db.RelapseEntity
import app.hibou.tracker.data.db.UrgeEntity
import app.hibou.tracker.data.db.UrgeWithTriggers
import app.hibou.tracker.data.transfer.AddictionCsvRow
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.Addiction
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.History
import app.hibou.tracker.domain.addiction.HistoryEntry
import app.hibou.tracker.domain.addiction.Relapse
import app.hibou.tracker.domain.addiction.Trigger
import app.hibou.tracker.domain.addiction.TriggerNameError
import app.hibou.tracker.domain.addiction.Urge
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.isUrgeOpen
import app.hibou.tracker.domain.addiction.periods
import app.hibou.tracker.domain.addiction.presetNamed
import app.hibou.tracker.domain.addiction.relapseDays
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AddictionRepository(private val dao: AddictionDao) {
    private val startingUrge = Mutex()

    val addictions: Flow<List<Addiction>> = dao.addictions().map { rows ->
        rows.map { Addiction(it.id, it.name, it.startAt, it.preset, it.owlColor) }
    }

    fun triggers(addictionId: Long): Flow<List<Trigger>> = dao.triggers(addictionId).map { rows ->
        rows.map { Trigger(it.id, it.builtin, it.name, it.hidden) }
    }

    fun relapses(addictionId: Long): Flow<List<Relapse>> = dao.relapses(addictionId).map { rows ->
        rows.map { Relapse(it.id, it.at, it.note) }
    }

    /** The times of the relapses of all addictions. */
    val relapseTimes: Flow<List<Instant>> = dao.relapseTimes()

    /** The relapses and urges of one addiction. */
    fun history(addictionId: Long, zone: ZoneId = ZoneId.systemDefault()): Flow<History> = combine(
        addictions,
        relapses(addictionId),
        dao.urges(addictionId),
        triggers(addictionId),
        dao.relapseTriggersOfAddiction(addictionId),
    ) { addictions, relapses, urges, triggers, marked ->
        val startAt = addictions.find { it.id == addictionId }?.startAt ?: Instant.EPOCH
        val triggerIds = marked.groupBy({ it.relapseId }, { it.triggerId })
        val times = relapses.map { it.at }
        // By the first tap of the day, which is where its period ends.
        val ended = periods(startAt, times, zone).associateBy { it.end }
        val timesInDay = relapseDays(times, zone).flatMap { day -> day.times.map { it to day.times.size } }.toMap()
        val ofRelapses = relapses.map {
            HistoryEntry.OfRelapse(it, ended[it.at], triggerIds[it.id].orEmpty().toSet(), timesInDay.getValue(it.at))
        }
        val entries = ofRelapses + urges.map { HistoryEntry.OfUrge(it.toUrge()) }
        History(startAt, entries.sortedByDescending { it.at }, triggers)
    }

    /** Adds the starting triggers too. With the name of a preset it is that preset. Returns null and changes nothing if the name is taken. */
    suspend fun addAddiction(name: String, startAt: Instant, owlColor: PaletteColor? = null): Long? =
        dao.insertAddictionWithTriggers(AddictionEntity(0, name, startAt, presetNamed(name), owlColor))
            .takeIf { it != -1L }

    suspend fun setOwlColor(id: Long, color: PaletteColor?) = dao.setOwlColor(id, color)

    /** The id of the addiction that a file calls [name], in either language if it is a preset. */
    suspend fun findAddiction(name: String): Long? = dao.findAddiction(name)?.id

    /** For a relapse happening now: it answers the open urge. Returns null and changes nothing if there is already a relapse at that second. */
    suspend fun addRelapse(addictionId: Long, at: Instant): Long? =
        dao.insertRelapseAndAnswer(RelapseEntity(0, addictionId, at, null), now = at).takeIf { it != -1L }

    /** Sets the time, the text and the triggers. The time must already be checked. */
    suspend fun updateRelapse(id: Long, at: Instant, note: String?, triggerIds: Set<Long>) =
        dao.updateRelapseWithTriggers(id, at, note, triggerIds)

    fun relapseTriggers(relapseId: Long): Flow<Set<Long>> = dao.relapseTriggers(relapseId).map { it.toSet() }

    /** The periods on both sides of it become one. The answer of an urge stays as it was marked. */
    suspend fun deleteRelapse(id: Long) = dao.deleteRelapse(id)

    /** Sets the time, the answer and the triggers. The time must already be checked. */
    suspend fun updateUrge(id: Long, at: Instant, outcome: UrgeOutcome?, triggerIds: Set<Long>) =
        dao.updateUrgeWithTriggers(id, at, outcome, triggerIds)

    /** The answer "It passed". An answer given before stays: the button can be tapped while its screen leaves. */
    suspend fun setUrgePassed(id: Long) = dao.setUrgePassed(id)

    /** The relapse it led to stays. */
    suspend fun deleteUrge(id: Long) = dao.deleteUrge(id)

    /** Saves an urge, or returns the open one. One at a time, so two taps save one. */
    suspend fun startUrge(addictionId: Long, at: Instant): Long = startingUrge.withLock {
        val open = latestUrge(addictionId).first()?.takeIf { isUrgeOpen(it.at, it.outcome, at) }
        open?.id ?: addUrge(addictionId, at)
    }

    suspend fun addUrge(addictionId: Long, at: Instant): Long =
        dao.insertUrge(UrgeEntity(0, addictionId, at, outcome = null))

    fun urge(id: Long): Flow<Urge?> = dao.urge(id).map { it?.toUrge() }

    /** Adds the trigger to the urge or takes it back. */
    suspend fun toggleUrgeTrigger(urgeId: Long, triggerId: Long) = dao.toggleUrgeTrigger(urgeId, triggerId)

    /** Only this one can be open. */
    fun latestUrge(addictionId: Long): Flow<Urge?> = dao.latestUrge(addictionId).map { it?.toUrge() }

    /** Answers the urge too. Returns null and changes nothing if the urge is gone, or there is a relapse at that second. */
    suspend fun addRelapseOfUrge(urgeId: Long, at: Instant): Long? =
        dao.insertRelapseOfUrge(urgeId, at).takeIf { it != -1L }

    /** For an urge recorded by mistake. Returns what was deleted. */
    suspend fun discardUrge(id: Long): Urge? = dao.takeUrge(id)?.toUrge()

    /** With its old id, time, answer and triggers, so it is the same urge again. */
    suspend fun restoreUrge(urge: Urge) =
        dao.insertUrgeWithTriggers(UrgeEntity(urge.id, urge.addictionId, urge.at, urge.outcome), urge.triggerIds)

    /** The new name decides whether it is a preset. Returns false and changes nothing if the name is blank or taken. */
    suspend fun renameAddiction(id: Long, name: String): Boolean =
        name.isNotBlank() && dao.renameAddiction(id, name.trim())

    /** With its relapses, urges and triggers. */
    suspend fun deleteAddiction(id: Long) = dao.deleteAddiction(id)

    /**
     * A null [id] adds a new trigger. Returns why the name is refused, or null when it is saved.
     * [builtinNames] are the starting triggers in the language on the screen.
     */
    suspend fun saveTrigger(
        addictionId: Long,
        id: Long?,
        name: String,
        builtinNames: Map<BuiltinTrigger, String>,
    ): TriggerNameError? = dao.saveTrigger(addictionId, id, name.trim(), builtinNames)

    /** Triggers are only hidden, never deleted: the history keeps pointing at them. */
    suspend fun setTriggerHidden(id: Long, hidden: Boolean) = dao.setTriggerHidden(id, hidden)

    /** All rows or none. [builtinNames] are the names of the starting triggers in every language. */
    suspend fun importRelapses(
        rows: List<AddictionCsvRow>,
        zone: ZoneId,
        builtinNames: Map<BuiltinTrigger, List<String>>,
        now: Instant = Instant.now(),
    ): ImportCount = dao.importRelapses(rows, zone, builtinNames, now)

    private fun UrgeWithTriggers.toUrge() =
        Urge(urge.id, urge.addictionId, urge.at, triggerIds.toSet(), urge.outcome)
}
