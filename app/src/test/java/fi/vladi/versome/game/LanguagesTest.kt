package fi.vladi.versome.game

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class LanguagesTest {
    @Test fun oldAndExtendedCatalogTextsRoundTrip() {
        val old = Json.decodeFromString(LocalText.serializer(), """{"en":"Moon","ru":"Луна"}""")
        assertEquals("Луна",old.inLanguage("ru-RU"))
        assertEquals("Moon",old.inLanguage("fi"))
        val extended = Json.decodeFromString(LocalText.serializer(), """{"en":"Moon","ru":"Луна","fi":"Kuu","nb":"Måne"}""")
        assertEquals("Kuu",extended.inLanguage("fi-FI"))
        assertEquals("Måne",extended.inLanguage("no"))
        assertEquals("Moon",extended.inLanguage("de"))
        assertEquals(extended,Json.decodeFromString(LocalText.serializer(),Json.encodeToString(LocalText.serializer(),extended)))
    }
    @Test fun incompleteLocalesRemainUnavailable() {
        assertEquals(25,Languages.target.size)
        assertEquals(setOf("en","ru"),Languages.active.keys)
        assertEquals("en",Languages.availableOrEnglish("fi-FI"))
        assertEquals("ru",Languages.availableOrEnglish("ru-RU"))
        assertEquals("en",Languages.availableOrEnglish("unsupported"))
    }
}
