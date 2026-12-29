package app.hibou.tracker.domain.addiction

/** With fewer relapses there are no conclusions. */
const val INSIGHTS_FROM = 5

/** With fewer relapses the conclusions give numbers only, without calling anything the riskiest. */
const val RISK_FROM = 20

/** The length of a part of the day; the parts are counted from midnight. */
const val HOUR_BLOCK = 3

data class Insights(
    /** Null if no relapse has a trigger. */
    val trigger: TriggerCount?,
    /** The first hour of the part of the day with the most relapses. */
    val fromHour: Int,
    val inHours: Int,
    /** The full days of the streak at which the most relapses came. */
    val streakDay: Long,
    val onStreakDay: Int,
    val namesRisk: Boolean,
)

/** Null without enough data. Of equal values the earliest hours and the shortest streak are taken. */
fun insights(distributions: Distributions): Insights? {
    if (distributions.relapses < INSIGHTS_FROM) return null
    val blocks = distributions.byHour.chunked(HOUR_BLOCK) { it.sum() }
    val block = blocks.indices.maxBy { blocks[it] }
    val day = distributions.byStreakDay.entries.maxBy { it.value }
    return Insights(
        trigger = distributions.triggers.firstOrNull(),
        fromHour = block * HOUR_BLOCK,
        inHours = blocks[block],
        streakDay = day.key,
        onStreakDay = day.value,
        namesRisk = distributions.relapses >= RISK_FROM,
    )
}
