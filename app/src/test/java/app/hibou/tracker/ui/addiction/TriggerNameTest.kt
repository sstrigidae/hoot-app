package app.hibou.tracker.ui.addiction

import app.hibou.tracker.domain.addiction.COMMON_TRIGGERS
import org.junit.Assert.assertEquals
import org.junit.Test

/** The names as version 1.0.1 had them in its strings. */
class TriggerNameTest {
    private fun names(language: String) = COMMON_TRIGGERS.map { allBuiltinTriggerNames().getValue(it)[if (language == "uk") 0 else 1] }

    @Test
    fun english() = assertEquals(
        listOf(
            "Boredom",
            "Stress",
            "Loneliness",
            "Tiredness",
            "Late evening in bed with the phone",
            "Social media",
            "Alcohol",
            "Skipped workout",
            "Quarrel or hurt feelings",
            "Rest",
            "N days have passed and I deserve it",
            "Procrastination",
        ),
        names("en"),
    )

    @Test
    fun ukrainian() = assertEquals(
        listOf(
            "Нудьга",
            "Стрес",
            "Самотність",
            "Втома",
            "Пізно ввечері в ліжку з телефоном",
            "Соцмережі",
            "Алкоголь",
            "Відмова від тренування",
            "Сварка чи образа",
            "Відпочинок",
            "Пройшло N днів і я заслужив",
            "Прокрастинація",
        ),
        names("uk"),
    )
}
