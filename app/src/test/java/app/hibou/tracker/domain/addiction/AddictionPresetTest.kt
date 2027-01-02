package app.hibou.tracker.domain.addiction

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddictionPresetTest {
    /** The order of the list. The keys are what the database and the copies hold, so they never change. */
    @Test
    fun thePresetsAreInTheOrderOfTheListUnderTheirStoredKeys() = assertEquals(
        listOf(
            "SMOKING", "ALCOHOL", "SOCIAL", "SWEETS", "CAFFEINE", "PORN",
            "GAMES", "FASTFOOD", "VAPING", "SHOPPING", "GAMBLING", "CANNABIS",
        ),
        AddictionPreset.entries.map { it.name },
    )

    @Test
    fun aPresetIsFoundInBothLanguagesWithoutCaseAndSpaces() {
        for (preset in AddictionPreset.entries) for (name in listOf(preset.nameUk, preset.nameEn)) {
            for (typed in listOf(name, name.uppercase(), " ${name.lowercase()} ")) {
                assertEquals(typed, preset, presetNamed(typed))
            }
        }
        for (name in listOf("Porn", "ПОРНО")) assertEquals(AddictionPreset.PORN, presetNamed(name))
        assertEquals(AddictionPreset.FASTFOOD, presetNamed("Fast food"))
        for (name in listOf("", "Example", "Alcohols", "Моє куріння")) assertNull(name, presetNamed(name))
    }

    @Test
    fun ofTwoWithTheSamePresetTheFirstGetsIt() = assertEquals(
        listOf(null, AddictionPreset.PORN, AddictionPreset.ALCOHOL, null),
        presetsOf(listOf("Example", "порно", "Alcohol", "Porn")),
    )

    @Test
    fun onlyThePresetsFollowTheLanguage() {
        val custom = Addiction(1, "Alcohol", Instant.EPOCH)
        val preset = custom.copy(preset = AddictionPreset.ALCOHOL)

        assertEquals(listOf("Alcohol", "Alcohol"), listOf("uk", "en").map(custom::shownName))
        assertEquals(listOf("Алкоголь", "Alcohol"), listOf("uk", "en").map(preset::shownName))
    }
}
