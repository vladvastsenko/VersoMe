package fi.vladi.versome.i18n

import fi.vladi.versome.game.Languages
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

class TranslationTableTest {
    private val directory = listOf(File("src/main/assets/i18n"), File("app/src/main/assets/i18n")).first { it.isDirectory }
    private val documents = directory.listFiles()!!.filter { it.extension == "json" }.associate { it.nameWithoutExtension to it.readText() }
    private val table = TranslationTable.fromJson(documents, Languages.active.keys)
    private fun dictionaries() = documents.mapValues { Json.decodeFromString<Map<String,String>>(it.value) }

    @Test fun normalizedLocalesAndEnglishFallback() {
        assertEquals("Hello!", table.format("en", TextKey.HELLO))
        assertEquals("Привет!", table.format("ru-RU", TextKey.HELLO))
        assertEquals("Hei!", table.format("fi-FI", TextKey.HELLO))
        assertEquals("Hello!", table.format("unknown", TextKey.HELLO))
    }

    @Test fun substitutionsRemainLiteral() {
        assertEquals("Hello, Vlad {0} $!", table.format("en", TextKey.HELLO_2, "Vlad {0} $"))
        assertEquals("Hei, Vlad!", table.format("fi", TextKey.HELLO_2, "Vlad"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidArgumentCountRejected() {
        table.format("en", TextKey.HELLO_2)
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompleteActiveDictionaryRejected() {
        val packs = dictionaries()
        TranslationTable(packs + ("ru" to packs.getValue("ru").minus("HELLO")), setOf("en","ru"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingPlaceholderRejected() {
        val packs = dictionaries()
        TranslationTable(packs + ("en" to (packs.getValue("en") + ("HELLO_2" to "Hello!"))), setOf("en"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun malformedPlaceholderRejected() {
        val packs = dictionaries()
        TranslationTable(packs + ("en" to (packs.getValue("en") + ("HELLO_2" to "Hello {0} {name}"))), setOf("en"))
    }
}
