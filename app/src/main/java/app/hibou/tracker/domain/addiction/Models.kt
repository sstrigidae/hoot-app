package app.hibou.tracker.domain.addiction

import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The triggers every new addiction starts with. The names are stored in the database. */
enum class BuiltinTrigger {
    BOREDOM, STRESS, LONELINESS, TIREDNESS, LATE_IN_BED_WITH_PHONE, SOCIAL_MEDIA, ALCOHOL, SKIPPED_WORKOUT,
    CONFLICT, REST, DESERVED_AFTER_DAYS, PROCRASTINATION,
}

/**
 * [BuiltinTrigger.PROCRASTINATION] came later than the others, so data from before it gets it once. Not where
 * the user has made a trigger of that name: these are the names it is shown with.
 */
fun lacksProcrastination(names: List<String>): Boolean =
    names.none { name -> listOf("Прокрастинація", "Procrastination").any { it.equals(name, ignoreCase = true) } }

enum class UrgeOutcome { RESISTED, RELAPSED }

/** With a [preset] the [name] is only what it was saved under; [shownName] is the one to show. */
data class Addiction(val id: Long, val name: String, val startAt: Instant, val preset: AddictionPreset? = null) {
    fun shownName(language: String) = preset?.name(language) ?: name
}

/** A [name] given by the user wins over the translated one of [builtin]. */
data class Trigger(val id: Long, val builtin: BuiltinTrigger?, val name: String?, val hidden: Boolean)

data class Relapse(val id: Long, val at: Instant, val note: String?)

/** [outcome] is only kept for urges saved by older versions; what is shown comes from [urgeOutcome]. */
data class Urge(
    val id: Long,
    val addictionId: Long,
    val at: Instant,
    val triggerIds: Set<Long>,
    val outcome: UrgeOutcome?,
)

sealed interface HistoryEntry {
    val at: Instant

    /** [period] is how long the one that this relapse ended has lasted. */
    data class OfRelapse(val relapse: Relapse, val period: Duration, val triggerIds: Set<Long>) : HistoryEntry {
        override val at get() = relapse.at
    }

    data class OfUrge(val urge: Urge) : HistoryEntry {
        override val at get() = urge.at
    }
}

/** The [entries] go from the newest. The [triggers] include the hidden ones. */
data class History(val startAt: Instant, val entries: List<HistoryEntry>, val triggers: List<Trigger>)

/** The entries by the local month they were in, keeping their order. */
fun byMonth(entries: List<HistoryEntry>, zone: ZoneId): Map<YearMonth, List<HistoryEntry>> =
    entries.groupBy { YearMonth.from(it.at.atZone(zone)) }
