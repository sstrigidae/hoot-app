package app.hibou.tracker.domain.addiction

import app.hibou.tracker.domain.PaletteColor
import app.hibou.tracker.domain.addiction.BuiltinTrigger.*
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The triggers an addiction can start with. The names of the entries are stored in the database. */
enum class BuiltinTrigger(val nameUk: String, val nameEn: String) {
    BOREDOM("Нудьга", "Boredom"),
    STRESS("Стрес", "Stress"),
    LONELINESS("Самотність", "Loneliness"),
    TIREDNESS("Втома", "Tiredness"),
    LATE_IN_BED_WITH_PHONE("Пізно ввечері в ліжку з телефоном", "Late evening in bed with the phone"),
    SOCIAL_MEDIA("Соцмережі", "Social media"),
    ALCOHOL("Алкоголь", "Alcohol"),
    SKIPPED_WORKOUT("Відмова від тренування", "Skipped workout"),
    CONFLICT("Сварка чи образа", "Quarrel or hurt feelings"),
    REST("Відпочинок", "Rest"),
    DESERVED_AFTER_DAYS("Пройшло N днів і я заслужив", "N days have passed and I deserve it"),
    PROCRASTINATION("Прокрастинація", "Procrastination"),
    COFFEE("Кава", "Coffee"),
    AFTER_MEAL("Після їжі", "After a meal"),
    SMOKE_BREAK("Перекур з колегами", "Smoke break with colleagues"),
    HAD_A_DRINK("Випив", "Had a drink"),
    FRIENDS_POUR("Друзі наливають", "Friends keep pouring"),
    CELEBRATION("Свято", "Celebration"),
    AFTER_WORK("Після роботи", "After work"),
    PHONE_NOTIFICATIONS("Сповіщення на телефоні", "Phone notifications"),
    WAITING_IN_LINE("Чекаю в черзі", "Waiting in line"),
    BEFORE_SLEEP("Перед сном", "Before sleep"),
    WITH_TEA_OR_COFFEE("До чаю чи кави", "With tea or coffee"),
    WAS_TREATED("Пригостили", "Someone treated me"),
    SLEPT_BADLY("Недоспав", "Slept badly"),
    WORK_OR_STUDY("Робота чи навчання", "Work or study"),
    FOR_COMPANY("За компанію", "Keeping others company"),
    EXPLICIT_CONTENT("Відвертий контент у стрічці", "Explicit content in the feed"),
    HOME_ALONE("Сам удома", "Home alone"),
    FRIENDS_INVITE("Друзі кличуть", "Friends invite me"),
    NEW_GAME("Вийшла нова гра", "A new game is out"),
    ONE_MORE_MATCH("«Ще один матч»", "“One more match”"),
    TOO_LAZY_TO_COOK("Ліньки готувати", "Too lazy to cook"),
    FRIENDS("Друзі", "Friends"),
    ON_THE_WAY_HOME("По дорозі додому", "On the way home"),
    DISCOUNTS("Знижки", "Discounts"),
    ADS("Реклама", "Ads"),
    PAYDAY("Зарплата", "Payday"),
    WIN_BACK("Хочу відігратися", "Want to win it back"),
    BETTING_ADS("Реклама ставок", "Betting ads"),
    ;

    fun name(language: String) = if (language == "uk") nameUk else nameEn

    /** In either language. A starting trigger is not added where there is one with its name already. */
    internal fun isNamed(name: String) = listOf(nameUk, nameEn).any { it.equals(name, ignoreCase = true) }
}

/** Every new addiction starts with these. */
val COMMON_TRIGGERS = listOf(
    BOREDOM, STRESS, LONELINESS, TIREDNESS, LATE_IN_BED_WITH_PHONE, SOCIAL_MEDIA,
    ALCOHOL, SKIPPED_WORKOUT, CONFLICT, REST, DESERVED_AFTER_DAYS, PROCRASTINATION,
)

/** What an addiction from the list of the popular ones gets besides [COMMON_TRIGGERS]. */
fun ownTriggers(preset: AddictionPreset?): List<BuiltinTrigger> = when (preset) {
    AddictionPreset.SMOKING -> listOf(COFFEE, AFTER_MEAL, SMOKE_BREAK, HAD_A_DRINK)
    AddictionPreset.ALCOHOL -> listOf(FRIENDS_POUR, CELEBRATION, AFTER_WORK)
    AddictionPreset.SOCIAL -> listOf(PHONE_NOTIFICATIONS, WAITING_IN_LINE, BEFORE_SLEEP)
    AddictionPreset.SWEETS -> listOf(AFTER_MEAL, WITH_TEA_OR_COFFEE, WAS_TREATED)
    AddictionPreset.CAFFEINE -> listOf(SLEPT_BADLY, WORK_OR_STUDY, FOR_COMPANY)
    AddictionPreset.PORN -> listOf(EXPLICIT_CONTENT, HOME_ALONE)
    AddictionPreset.GAMES -> listOf(FRIENDS_INVITE, NEW_GAME, ONE_MORE_MATCH)
    AddictionPreset.FASTFOOD -> listOf(TOO_LAZY_TO_COOK, FRIENDS, ON_THE_WAY_HOME)
    AddictionPreset.VAPING -> listOf(COFFEE, FOR_COMPANY, HAD_A_DRINK)
    AddictionPreset.SHOPPING -> listOf(DISCOUNTS, ADS, PAYDAY)
    AddictionPreset.GAMBLING -> listOf(WIN_BACK, PAYDAY, BETTING_ADS)
    AddictionPreset.CANNABIS -> listOf(FRIENDS, BEFORE_SLEEP, HAD_A_DRINK)
    null -> emptyList()
}

/** All that a trigger is called: its own name and both names of the starting one it is, renamed or not. */
fun triggerNames(builtin: BuiltinTrigger?, name: String?): List<String> =
    listOfNotNull(name, builtin?.nameUk, builtin?.nameEn)

/** The own triggers of [preset] that an addiction with triggers of these [names] does not have yet. */
fun newTriggers(preset: AddictionPreset?, names: List<String>): List<BuiltinTrigger> =
    ownTriggers(preset).filterNot { names.any(it::isNamed) }

/** The starting trigger that says the same as the addiction itself, so it is hidden there. */
fun sameTrigger(preset: AddictionPreset?): BuiltinTrigger? = when (preset) {
    AddictionPreset.ALCOHOL -> BuiltinTrigger.ALCOHOL
    AddictionPreset.SOCIAL -> BuiltinTrigger.SOCIAL_MEDIA
    else -> null
}

/** What the user answered, never computed from the relapses. */
enum class UrgeOutcome { RESISTED, RELAPSED }

/** With a [preset] the [name] is only what it was saved under; [shownName] is the one to show. */
data class Addiction(
    val id: Long,
    val name: String,
    val startAt: Instant,
    val preset: AddictionPreset? = null,
    val owlColor: PaletteColor? = null,
) {
    fun shownName(language: String) = preset?.name(language) ?: name
}

/** A [name] given by the user wins over the translated one of [builtin]. */
data class Trigger(val id: Long, val builtin: BuiltinTrigger?, val name: String?, val hidden: Boolean)

data class Relapse(val id: Long, val at: Instant, val note: String?)

/** A null [outcome] is no answer. */
data class Urge(
    val id: Long,
    val addictionId: Long,
    val at: Instant,
    val triggerIds: Set<Long>,
    val outcome: UrgeOutcome?,
)

sealed interface HistoryEntry {
    val at: Instant

    /**
     * One tap. [period] is the clean one that its day ended, null unless it is the first tap of the day.
     * [timesInDay] counts all the taps of that day.
     */
    data class OfRelapse(
        val relapse: Relapse,
        val period: Period?,
        val triggerIds: Set<Long>,
        val timesInDay: Int,
    ) : HistoryEntry {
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
