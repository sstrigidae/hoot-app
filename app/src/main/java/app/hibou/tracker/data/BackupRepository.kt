package app.hibou.tracker.data

import app.hibou.tracker.data.catalog.CatalogExercise
import app.hibou.tracker.data.db.AddictionEntity
import app.hibou.tracker.data.db.AllRows
import app.hibou.tracker.data.db.BackupDao
import app.hibou.tracker.data.db.CustomExerciseEntity
import app.hibou.tracker.data.db.CustomExerciseZoneEntity
import app.hibou.tracker.data.db.RelapseEntity
import app.hibou.tracker.data.db.RelapseTriggerEntity
import app.hibou.tracker.data.db.TriggerEntity
import app.hibou.tracker.data.db.UrgeEntity
import app.hibou.tracker.data.db.UrgeTriggerEntity
import app.hibou.tracker.data.db.WorkoutSetEntity
import app.hibou.tracker.data.settings.SettingsStore
import app.hibou.tracker.data.transfer.BACKUP_VERSION
import app.hibou.tracker.data.transfer.Backup
import app.hibou.tracker.data.transfer.BackupAddiction
import app.hibou.tracker.data.transfer.BackupExercise
import app.hibou.tracker.data.transfer.BackupJson
import app.hibou.tracker.data.transfer.BackupRelapse
import app.hibou.tracker.data.transfer.BackupSet
import app.hibou.tracker.data.transfer.BackupSettings
import app.hibou.tracker.data.transfer.BackupTrigger
import app.hibou.tracker.data.transfer.BackupUrge
import app.hibou.tracker.data.transfer.parseBackup
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.newTriggers
import app.hibou.tracker.domain.addiction.presetsOf
import app.hibou.tracker.domain.addiction.sameTrigger
import app.hibou.tracker.domain.addiction.triggerNames
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The first version of the file whose addictions had the trigger. */
private const val PROCRASTINATION_VERSION = 3

/** The first version of the file with the presets. */
private const val PRESET_VERSION = 5

/** The first version of the file with the answers of the urges. */
private const val OUTCOME_VERSION = 6

/** The first version of the file whose addictions from the list had their own triggers. */
private const val OWN_TRIGGERS_VERSION = 8

/** The copy of everything: both sections and the settings. */
class BackupRepository(
    private val dao: BackupDao,
    private val catalog: List<CatalogExercise>,
    private val settings: SettingsStore,
) {
    /** Counted like [Backup.recordCount]. */
    val recordCount: Flow<Int> = dao.recordCount()

    suspend fun backup(now: Instant): Backup {
        val rows = dao.read()
        val zones = rows.zones.groupBy { it.exerciseId }
        val triggers = rows.triggers.groupBy { it.addictionId }
        val relapses = rows.relapses.groupBy { it.addictionId }
        val urges = rows.urges.groupBy { it.addictionId }
        val relapseTriggerIds = rows.relapseTriggers.groupBy({ it.relapseId }, { it.triggerId })
        val urgeTriggerIds = rows.urgeTriggers.groupBy({ it.urgeId }, { it.triggerId })
        val lastId = settings.lastAddictionId.first()
        return Backup(
            formatVersion = BACKUP_VERSION,
            exportedAt = now,
            settings = BackupSettings(
                weeklyGoalDays = settings.weeklyGoal.first(),
                // It may be deleted by now.
                lastAddictionId = lastId.takeIf { rows.addictions.any { it.id == lastId } },
            ),
            customExercises = rows.exercises.map { exercise ->
                val levels = zones[exercise.id].orEmpty().associate { it.zone to it.level }
                BackupExercise(exercise.id, exercise.name, exercise.type, levels)
            },
            sets = rows.sets.map { BackupSet(it.id, it.exerciseId, it.at, it.weightKg, it.reps, it.seconds) },
            addictions = rows.addictions.map { addiction ->
                BackupAddiction(
                    id = addiction.id,
                    name = addiction.name,
                    preset = addiction.preset,
                    owlColor = addiction.owlColor,
                    startAt = addiction.startAt,
                    triggers = triggers[addiction.id].orEmpty()
                        .map { BackupTrigger(it.id, it.builtin, it.name, it.hidden) },
                    relapses = relapses[addiction.id].orEmpty()
                        .map { BackupRelapse(it.id, it.at, it.note, relapseTriggerIds[it.id].orEmpty()) },
                    urges = urges[addiction.id].orEmpty()
                        .map { BackupUrge(it.id, it.at, urgeTriggerIds[it.id].orEmpty(), it.outcome) },
                )
            },
        )
    }

    fun parse(text: String): BackupJson = parseBackup(text, catalog.associate { it.id to it.type })

    /** Replaces both sections, or changes no record if it fails. The [backup] must already be checked. */
    suspend fun replaceRecords(backup: Backup) {
        // First, so that no journey of a replaced addiction is left if a later step fails.
        try {
            settings.forgetJourneys()
        } catch (_: IOException) {
            // The records are restored anyway, and replaceSettings reports that the settings cannot be written.
        }
        dao.replace(backup.toRows(), oldUrges = backup.formatVersion < OUTCOME_VERSION)
    }

    /** Only after [replaceRecords]: they name one of its addictions. */
    suspend fun replaceSettings(backup: Backup) = with(backup.settings) {
        settings.replace(weeklyGoalDays, lastAddictionId)
    }

    /** What the update of the database adds too. They come last, so their new ids are free. */
    private fun Backup.procrastination() = if (formatVersion >= PROCRASTINATION_VERSION) {
        emptyList()
    } else {
        addictions.filter { addiction -> addiction.triggers.mapNotNull { it.name }.none(BuiltinTrigger.PROCRASTINATION::isNamed) }
            .map { TriggerEntity(0, it.id, BuiltinTrigger.PROCRASTINATION, null, hidden = false) }
    }

    /** Like [procrastination], for the own triggers of the [presets]. */
    private fun Backup.missingOwnTriggers(presets: List<AddictionPreset?>) = if (formatVersion >= OWN_TRIGGERS_VERSION) {
        emptyList()
    } else {
        addictions.zip(presets).flatMap { (addiction, preset) ->
            newTriggers(preset, addiction.triggers.flatMap { triggerNames(it.builtin, it.name) })
                .map { TriggerEntity(0, addiction.id, it, null, hidden = false) }
        }
    }

    /** As the update of the database does, an older file gets the trigger that says the same as the addiction hidden. */
    private fun Backup.triggerRows(presets: List<AddictionPreset?>) =
        addictions.zip(presets).flatMap { (addiction, preset) ->
            val same = if (formatVersion < OWN_TRIGGERS_VERSION) sameTrigger(preset) else null
            addiction.triggers.map {
                val hidden = it.hidden || (it.name == null && it.builtin == same)
                TriggerEntity(it.id, addiction.id, it.builtin, it.name, hidden)
            }
        }

    /** One for each addiction. In an older file they are found by the names, as in the update of the database. */
    private fun Backup.presets() =
        if (formatVersion >= PRESET_VERSION) addictions.map { it.preset } else presetsOf(addictions.map { it.name })

    private fun Backup.toRows(): AllRows {
        val presets = presets()
        return AllRows(
            exercises = customExercises.map { CustomExerciseEntity(it.id, it.name, it.type) },
            zones = customExercises.flatMap { exercise ->
                exercise.zones.map { (zone, level) -> CustomExerciseZoneEntity(exercise.id, zone, level) }
            },
            sets = sets.map { WorkoutSetEntity(it.id, it.exerciseId, it.at, it.weightKg, it.reps, it.seconds) },
            addictions = addictions.zip(presets) { it, preset ->
                AddictionEntity(it.id, it.name, it.startAt, preset, it.owlColor)
            },
            triggers = triggerRows(presets) + procrastination() + missingOwnTriggers(presets),
            relapses = addictions.flatMap { addiction ->
                addiction.relapses.map { RelapseEntity(it.id, addiction.id, it.at, it.note) }
            },
            relapseTriggers = addictions.flatMap { it.relapses }.flatMap { relapse ->
                relapse.triggerIds.map { RelapseTriggerEntity(relapse.id, it) }
            },
            urges = addictions.flatMap { addiction ->
                addiction.urges.map { UrgeEntity(it.id, addiction.id, it.at, it.outcome) }
            },
            urgeTriggers = addictions.flatMap { it.urges }.flatMap { urge ->
                urge.triggerIds.map { UrgeTriggerEntity(urge.id, it) }
            },
        )
    }
}
