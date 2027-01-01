package app.hibou.tracker.domain.addiction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltinTriggerTest {
    @Test
    fun ownTriggersOfEachPreset() {
        val own = AddictionPreset.entries.associateWith { preset -> ownTriggers(preset).map { it.nameUk } }

        assertEquals(
            mapOf(
                AddictionPreset.SMOKING to listOf("Кава", "Після їжі", "Перекур з колегами", "Випив"),
                AddictionPreset.ALCOHOL to listOf("Друзі наливають", "Свято", "Після роботи"),
                AddictionPreset.SOCIAL to listOf("Сповіщення на телефоні", "Чекаю в черзі", "Перед сном"),
                AddictionPreset.SWEETS to listOf("Після їжі", "До чаю чи кави", "Пригостили"),
                AddictionPreset.CAFFEINE to listOf("Недоспав", "Робота чи навчання", "За компанію"),
                AddictionPreset.PORN to listOf("Відвертий контент у стрічці", "Сам удома"),
                AddictionPreset.GAMES to listOf("Друзі кличуть", "Вийшла нова гра", "«Ще один матч»"),
                AddictionPreset.FASTFOOD to listOf("Ліньки готувати", "Друзі", "По дорозі додому"),
                AddictionPreset.VAPING to listOf("Кава", "За компанію", "Випив"),
                AddictionPreset.SHOPPING to listOf("Знижки", "Реклама", "Зарплата"),
                AddictionPreset.GAMBLING to listOf("Хочу відігратися", "Зарплата", "Реклама ставок"),
                AddictionPreset.CANNABIS to listOf("Друзі", "Перед сном", "Випив"),
            ),
            own,
        )
        assertEquals(emptyList<BuiltinTrigger>(), ownTriggers(null))
    }

    @Test
    fun onlyAlcoholAndSocialMediaHaveTheSameTrigger() = assertEquals(
        mapOf(AddictionPreset.ALCOHOL to BuiltinTrigger.ALCOHOL, AddictionPreset.SOCIAL to BuiltinTrigger.SOCIAL_MEDIA),
        AddictionPreset.entries.mapNotNull { preset -> sameTrigger(preset)?.let { preset to it } }.toMap(),
    )

    @Test
    fun newTriggersSkipTheTakenNamesInBothLanguages() = assertEquals(
        listOf(BuiltinTrigger.AFTER_WORK),
        newTriggers(AddictionPreset.ALCOHOL, listOf("friends keep pouring", "СВЯТО")),
    )

    @Test
    fun namesDifferWithinAnAddiction() {
        for (preset in AddictionPreset.entries + null) {
            for (language in listOf("uk", "en")) {
                val names = (COMMON_TRIGGERS + ownTriggers(preset)).map { it.name(language).lowercase() }
                assertEquals("$preset $language", names.distinct(), names)
            }
        }
    }

    /** The old key of [BuiltinTrigger.REST] was longer, and everything beginning like it is read as REST. */
    @Test
    fun noKeyLooksLikeTheOldOneOfRest() =
        assertTrue(BuiltinTrigger.entries.none { it.name.startsWith("REST") && it.name.length > 4 })
}
