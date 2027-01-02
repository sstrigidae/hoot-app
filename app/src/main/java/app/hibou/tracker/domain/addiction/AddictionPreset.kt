package app.hibou.tracker.domain.addiction

/** The popular addictions to choose from. In the order of the list. The names of the entries are stored in the database. */
enum class AddictionPreset(val nameUk: String, val nameEn: String, private vararg val otherNames: String) {
    SMOKING("Куріння", "Smoking"),
    ALCOHOL("Алкоголь", "Alcohol"),
    SOCIAL("Соцмережі", "Social media"),
    SWEETS("Солодощі", "Sweets"),
    CAFFEINE("Кофеїн", "Caffeine"),
    PORN("Порнографія", "Pornography", "Порно", "Porn"),
    GAMES("Відеоігри", "Video games"),
    FASTFOOD("Фастфуд", "Junk food", "Fast food"),
    VAPING("Вейп", "Vaping"),
    SHOPPING("Покупки", "Shopping"),
    GAMBLING("Азартні ігри", "Gambling"),
    CANNABIS("Канабіс", "Cannabis"),
    ;

    fun name(language: String) = if (language == "uk") nameUk else nameEn

    internal fun isNamed(name: String) =
        (listOf(nameUk, nameEn) + otherNames).any { it.equals(name.trim(), ignoreCase = true) }
}

/** The preset with this name in either language, null if there is none. */
fun presetNamed(name: String): AddictionPreset? = AddictionPreset.entries.find { it.isNamed(name) }

/** For the addictions from before the presets: what each of them becomes. Of two with the same preset, the first. */
fun presetsOf(names: List<String>): List<AddictionPreset?> {
    val used = mutableSetOf<AddictionPreset>()
    return names.map { name -> presetNamed(name)?.takeIf(used::add) }
}
