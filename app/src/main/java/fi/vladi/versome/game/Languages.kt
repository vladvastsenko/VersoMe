package fi.vladi.versome.game

import java.util.Locale

/** Enable a locale only once all UI/export strings and catalog content are translated. */
object Languages {
    val names = linkedMapOf(
        "en" to "English", "fi" to "Suomi", "ru" to "Русский", "et" to "Eesti",
        "sv" to "Svenska", "nb" to "Norsk bokmål", "da" to "Dansk", "it" to "Italiano",
        "fr" to "Français", "es" to "Español", "de" to "Deutsch", "pl" to "Polski",
        "lt" to "Lietuvių", "lv" to "Latviešu", "nl" to "Nederlands", "pt" to "Português",
        "cs" to "Čeština", "sk" to "Slovenčina", "hu" to "Magyar", "ro" to "Română",
        "bg" to "Български", "hr" to "Hrvatski", "sl" to "Slovenščina", "el" to "Ελληνικά", "uk" to "Українська"
    )
    val target = names.keys.toSet()
    // The CI localization gate checks every enabled language against both dictionaries and content.
    private val enabledCodes = setOf("en", "fi", "ru")
    val active = names.filterKeys { it in enabledCodes }
    fun normalize(code: String): String {
        val language = code.trim().lowercase(Locale.ROOT).replace('_','-').substringBefore('-')
        return when(language) {
            "no" -> "nb"
            else -> language
        }
    }
    fun availableOrEnglish(code: String) = normalize(code).takeIf { it in active } ?: "en"
}
