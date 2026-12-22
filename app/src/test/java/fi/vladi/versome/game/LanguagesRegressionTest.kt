package fi.vladi.versome.game

import org.junit.Assert.*
import org.junit.Test

class LanguagesRegressionTest {
    @Test fun targetLocalesAreUniqueAndComplete() {
        assertEquals(25, Languages.target.size)
        assertTrue(Languages.target.containsAll(Languages.active.keys))
        assertTrue("en" in Languages.active)
    }

    @Test fun regionalAndLegacyIdentifiersNormalize() {
        assertEquals("ru", Languages.normalize(" RU_ru "))
        assertEquals("en", Languages.normalize("EN-US"))
        assertEquals("nb", Languages.normalize("no_NO"))
    }

    @Test fun onlyTranslatedLocalesCanBeSelected() {
        assertEquals("ru", Languages.availableOrEnglish("ru-RU"))
        assertEquals("en", Languages.availableOrEnglish(""))
        assertEquals("en", Languages.availableOrEnglish("xx-ZZ"))
        for (locale in Languages.target) {
            assertEquals(if (locale in Languages.active) locale else "en",
                Languages.availableOrEnglish(locale))
        }
    }
}
