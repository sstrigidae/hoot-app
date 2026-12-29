package app.hibou.tracker.domain.addiction

import java.time.Instant

/** The triggers every new addiction starts with. The names are stored in the database. */
enum class BuiltinTrigger {
    BOREDOM, STRESS, LONELINESS, TIREDNESS, LATE_IN_BED_WITH_PHONE, SOCIAL_MEDIA, ALCOHOL, SKIPPED_WORKOUT,
    CONFLICT, REST, DESERVED_AFTER_DAYS,
}

enum class UrgeOutcome { RESISTED, RELAPSED }

data class Addiction(val id: Long, val name: String, val startAt: Instant)

/** A [name] given by the user wins over the translated one of [builtin]. */
data class Trigger(val id: Long, val builtin: BuiltinTrigger?, val name: String?, val hidden: Boolean)

data class Relapse(val id: Long, val at: Instant, val note: String?)

/** A null [outcome] means it got no answer: it is still going, or the app was closed. */
data class Urge(val id: Long, val addictionId: Long, val at: Instant, val triggerId: Long?, val outcome: UrgeOutcome?)
