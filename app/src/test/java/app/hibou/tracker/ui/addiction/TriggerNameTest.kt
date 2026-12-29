package app.hibou.tracker.ui.addiction

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.hibou.tracker.domain.addiction.BuiltinTrigger
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class TriggerNameTest {
    private fun names() = BuiltinTrigger.entries.map {
        ApplicationProvider.getApplicationContext<Context>().getString(triggerName(it))
    }

    @Test
    @Config(qualifiers = "en")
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
        names(),
    )

    @Test
    @Config(qualifiers = "uk")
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
        names(),
    )
}
