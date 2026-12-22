package fi.vladi.versome.i18n

import android.content.Context
import fi.vladi.versome.game.Languages
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/** One dictionary for Compose, the avatar editor, achievements and exported cards. */
class TranslationTable(private val translations: Map<String, Map<String, String>>,
                       requiredLanguages: Set<String>) {
    private val byName = TextKey.entries.associateBy { it.name }
    private val placeholders = Regex("\\{([0-9]+)\\}")
    init {
        require("en" in requiredLanguages && translations.keys.all { it in Languages.target })
        require(translations.keys.containsAll(requiredLanguages))
        for ((language, messages) in translations) {
            require(messages.keys.all { it in byName }) { "Unknown message key: $language" }
            if (language in requiredLanguages) require(messages.keys == byName.keys) { "Incomplete translation: $language" }
            for ((id, text) in messages) {
                val key = byName.getValue(id)
                val indices = placeholders.findAll(text).map { it.groupValues[1].toInt() }.toSet()
                require(text.isNotBlank() && indices == (0 until key.argumentCount).toSet() &&
                    placeholders.replace(text,"").none { it == '{' || it == '}' }) { "Invalid template: $language/$id" }
            }
        }
    }

    /** Substitute each numbered field once; names and other values remain literal. */
    fun format(language: String, key: TextKey, vararg args: Any): String {
        require(args.size == key.argumentCount) { "Wrong argument count for ${key.name}" }
        val template = translations[Languages.normalize(language)]?.get(key.name)
            ?: translations.getValue("en").getValue(key.name)
        return placeholders.replace(template) { match -> args[match.groupValues[1].toInt()].toString() }
    }

    companion object {
        fun fromJson(documents: Map<String,String>, requiredLanguages: Set<String>): TranslationTable =
            TranslationTable(documents.mapValues { (_, text) -> Json.decodeFromString<Map<String,String>>(text) },requiredLanguages)
    }
}

object UiStrings {
    @Volatile private var table: TranslationTable? = null
    fun initialize(context: Context) {
        if (table != null) return
        synchronized(this) {
            if (table != null) return
            val assets = context.assets
            val files = assets.list("i18n").orEmpty().filter { it.endsWith(".json") }
            val documents = files.associate { file -> file.removeSuffix(".json") to
                assets.open("i18n/$file").bufferedReader(Charsets.UTF_8).use { it.readText() } }
            table = TranslationTable.fromJson(documents,Languages.active.keys)
        }
    }
    fun text(language: String, key: TextKey, vararg args: Any): String =
        checkNotNull(table) { "UI translations have not been initialized" }.format(language,key,*args)
}
fun tr(lang: String, key: TextKey, vararg args: Any): String = UiStrings.text(lang,key,*args)
