package app.hibou.tracker.data.transfer

import app.hibou.tracker.data.settings.WEEKLY_GOAL_RANGE
import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.AddictionPreset
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import app.hibou.tracker.domain.addiction.UrgeOutcome
import app.hibou.tracker.domain.addiction.triggerNameError
import app.hibou.tracker.domain.sport.CUSTOM_PREFIX
import app.hibou.tracker.domain.sport.ExerciseType
import app.hibou.tracker.domain.sport.Involvement
import app.hibou.tracker.domain.sport.MAX_VALUE
import app.hibou.tracker.domain.sport.MuscleZone
import app.hibou.tracker.domain.sport.WorkoutSet
import app.hibou.tracker.domain.sport.fits
import java.time.DateTimeException
import java.time.Instant
import java.time.temporal.ChronoUnit
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

/** Grows only with a change that older versions of the app cannot read. */
const val BACKUP_VERSION = 8

/** Everything the app keeps. Only "preset" and "outcome" have a default, so a file with another part missing is refused. */
@Serializable
data class Backup(
    val formatVersion: Int,
    @Serializable(InstantSerializer::class) val exportedAt: Instant,
    val settings: BackupSettings,
    val customExercises: List<BackupExercise>,
    val sets: List<BackupSet>,
    val addictions: List<BackupAddiction>,
) {
    /** Triggers are not counted: every addiction starts with a list of them. */
    val recordCount
        get() = customExercises.size + sets.size + addictions.sumOf { 1 + it.relapses.size + it.urges.size }
}

/** Up to version 3 it also had "lockEnabled", which is ignored. */
@Serializable
data class BackupSettings(val weeklyGoalDays: Int, val lastAddictionId: Long?)

@Serializable
data class BackupExercise(
    val id: String,
    val name: String,
    val type: ExerciseType,
    val zones: Map<MuscleZone, Involvement>,
)

@Serializable
data class BackupSet(
    val id: Long,
    val exerciseId: String,
    @Serializable(InstantSerializer::class) val at: Instant,
    val weightKg: Double?,
    val reps: Int?,
    val seconds: Int?,
)

/** The [preset] is left out for a custom addiction, and came in version 5. [owlColor] came in version 8. */
@Serializable
data class BackupAddiction(
    val id: Long,
    val name: String,
    val preset: AddictionPreset? = null,
    @Serializable(InstantSerializer::class) val startAt: Instant,
    val triggers: List<@Serializable(TriggerSerializer::class) BackupTrigger>,
    val relapses: List<BackupRelapse>,
    val urges: List<@Serializable(UrgeSerializer::class) BackupUrge>,
    val owlColor: PaletteColor? = null,
)

@Serializable
data class BackupTrigger(val id: Long, val builtin: BuiltinTrigger?, val name: String?, val hidden: Boolean)

@Serializable
data class BackupRelapse(
    val id: Long,
    @Serializable(InstantSerializer::class) val at: Instant,
    val note: String?,
    val triggerIds: List<Long>,
)

/** The [outcome] is left out without an answer, and came in version 6. */
@Serializable
data class BackupUrge(
    val id: Long,
    @Serializable(InstantSerializer::class) val at: Instant,
    val triggerIds: List<Long>,
    val outcome: UrgeOutcome? = null,
)

/** In version 1 an urge had one trigger or null, in "triggerId". */
private object UrgeSerializer : JsonTransformingSerializer<BackupUrge>(BackupUrge.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        val triggerId = (element as? JsonObject)?.get("triggerId") ?: return element
        val triggerIds = JsonArray(listOf(triggerId).filter { it != JsonNull })
        return JsonObject(element - "triggerId" + ("triggerIds" to triggerIds))
    }
}

/** Up to version 6 the key of [BuiltinTrigger.REST] was longer. */
private object TriggerSerializer : JsonTransformingSerializer<BackupTrigger>(BackupTrigger.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement {
        val builtin = (element as? JsonObject)?.get("builtin") as? JsonPrimitive ?: return element
        if (!builtin.content.startsWith("REST_")) return element
        return JsonObject(element + ("builtin" to JsonPrimitive(BuiltinTrigger.REST.name)))
    }
}

/** Read first, because the rest of a newer file can be anything. */
@Serializable
private data class BackupVersion(val formatVersion: Int)

/** ISO 8601 in UTC, in whole seconds as in the database. */
private object InstantSerializer : KSerializer<Instant> {
    override val descriptor = PrimitiveSerialDescriptor("app.hibou.tracker.Instant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) =
        encoder.encodeString(value.truncatedTo(ChronoUnit.SECONDS).toString())

    override fun deserialize(decoder: Decoder): Instant =
        Instant.parse(decoder.decodeString()).truncatedTo(ChronoUnit.SECONDS)
}

enum class BackupError { NOT_A_BACKUP, NEWER_VERSION }

sealed interface BackupJson {
    data class Valid(val backup: Backup) : BackupJson

    data class Invalid(val error: BackupError) : BackupJson
}

// A field added without a new version is not an error, nor is one that is no longer used.
private val json = Json { ignoreUnknownKeys = true }

fun backupJson(backup: Backup): String = json.encodeToString(backup)

/** The whole file checked, so that it can be written as it is. [catalog] are the types of the built-in exercises. */
fun parseBackup(text: String, catalog: Map<String, ExerciseType>): BackupJson {
    val backup = try {
        val version = json.decodeFromString<BackupVersion>(text).formatVersion
        if (version > BACKUP_VERSION) return BackupJson.Invalid(BackupError.NEWER_VERSION)
        json.decodeFromString<Backup>(text)
    } catch (_: IllegalArgumentException) {
        return BackupJson.Invalid(BackupError.NOT_A_BACKUP)
    } catch (_: DateTimeException) {
        return BackupJson.Invalid(BackupError.NOT_A_BACKUP)
    }
    return if (backup.isConsistent(catalog)) {
        BackupJson.Valid(backup)
    } else {
        BackupJson.Invalid(BackupError.NOT_A_BACKUP)
    }
}

/**
 * The calendar cannot show just any [Instant]. The future is allowed: the clock may have been ahead when a
 * record was made, and the backup of it must not be refused.
 */
private val TIMES = Instant.parse("0000-01-01T00:00:00Z")..Instant.parse("9999-12-31T23:59:59Z")

/** Zero means "no id yet" to the database, and after the largest one it could not make new ones. */
private val IDS = 1L..Int.MAX_VALUE

private fun Backup.times(): List<Instant> = sets.map { it.at } +
    addictions.flatMap { addiction ->
        addiction.relapses.map { it.at } + addiction.urges.map { it.at } + addiction.startAt
    }

private fun Backup.isConsistent(catalog: Map<String, ExerciseType>): Boolean {
    val types = catalog + customExercises.associate { it.id to it.type }
    return formatVersion in 1..BACKUP_VERSION &&
        times().all { it in TIMES } &&
        settings.weeklyGoalDays in WEEKLY_GOAL_RANGE &&
        (settings.lastAddictionId == null || addictions.any { it.id == settings.lastAddictionId }) &&
        customExercises.areUnique { it.id } &&
        customExercises.all { it.id.startsWith(CUSTOM_PREFIX) && it.name.isNotBlank() } &&
        sets.map { it.id }.areIds() &&
        sets.all { it.isValid(types[it.exerciseId]) } &&
        addictions.map { it.id }.areIds() &&
        addictions.areUnique { it.name } &&
        addictions.mapNotNull { it.preset }.areUnique { it } &&
        addictions.flatMap { it.triggers }.map { it.id }.areIds() &&
        addictions.flatMap { it.relapses }.map { it.id }.areIds() &&
        addictions.flatMap { it.urges }.map { it.id }.areIds() &&
        addictions.all { it.isValid() }
}

private fun <T> List<T>.areUnique(key: (T) -> Any) = distinctBy(key).size == size

private fun List<Long>.areIds() = all { it in IDS } && areUnique { it }

/** A null [type] is an unknown exercise. */
private fun BackupSet.isValid(type: ExerciseType?): Boolean {
    val max = MAX_VALUE.toInt()
    return type != null &&
        WorkoutSet(id, exerciseId, at, weightKg, reps, seconds).fits(type) &&
        (weightKg == null || weightKg in 0.0..max.toDouble()) &&
        (reps == null || reps in 1..max) &&
        (seconds == null || seconds in 1..max)
}

private fun BackupAddiction.isValid(): Boolean {
    val known = triggers.mapTo(mutableSetOf()) { it.id }
    fun areTriggers(ids: List<Long>) = ids.areUnique { it } && known.containsAll(ids)

    return name.isNotBlank() &&
        triggers.all { if (it.name == null) it.builtin != null else triggerNameError(it.name, emptyList()) == null } &&
        relapses.areUnique { it.at } &&
        relapses.all { it.at > startAt && areTriggers(it.triggerIds) } &&
        urges.all { areTriggers(it.triggerIds) }
}
