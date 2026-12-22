package fi.vladi.versome.game

import java.util.Locale

/** Enable a locale only once all interface/export strings and catalog content are translated. */
object Languages {
    val target = linkedSetOf("en","fi","ru","et","sv","nb","da","it","fr","es","de","pl","lt","lv","nl","pt","cs","sk","hu","ro","bg","hr","sl","el","uk")
    val active = linkedMapOf("en" to "English", "ru" to "Русский")
    fun normalize(code: String): String {
        val language = code.trim().lowercase(Locale.ROOT).replace('_','-').substringBefore('-')
        return when(language) {
            "no" -> "nb"
            else -> language
        }
    }
    fun availableOrEnglish(code: String) = normalize(code).takeIf { it in active } ?: "en"
}
