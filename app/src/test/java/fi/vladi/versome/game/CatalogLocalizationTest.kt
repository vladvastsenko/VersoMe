package fi.vladi.versome.game

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.Assert.*
import org.junit.Test

class CatalogLocalizationTest {
    private val directory = listOf(File("src/main/assets"), File("app/src/main/assets")).first { File(it, "catalog.json").isFile }
    private val original = Json.decodeFromString(Catalog.serializer(), File(directory,"catalog.json").readText())
    private val finnish = Json.decodeFromString<Map<String,String>>(File(directory,"catalog-i18n/fi.json").readText())
    private val translated = CatalogLocalization.withPacks(original, mapOf("fi" to finnish), setOf("en","ru"))

    @Test fun overlaysPreserveIdentityAndMatching() {
        assertEquals(original.version, translated.version)
        for ((a,b) in original.universes.zip(translated.universes)) {
            assertEquals(a.id,b.id)
            assertEquals(a.characters.map { it.id to it.traits },b.characters.map { it.id to it.traits })
            assertEquals(a.characters.map { it.name to it.rarity },b.characters.map { it.name to it.rarity })
            assertEquals(a.questions.map { it.id },b.questions.map { it.id })
            assertEquals(a.questions.flatMap { it.answers }.map { it.id to it.weights },
                b.questions.flatMap { it.answers }.map { it.id to it.weights })
            var session = QuizEngine.newSession(original,a,42)
            for (q in QuizEngine.questions(a,session)) session = QuizEngine.append(a,session,q.answers.first().id)
            assertTrue(QuizEngine.canResume(translated,session))
            assertEquals(QuizEngine.profile(a,session),QuizEngine.profile(b,session))
            assertEquals(QuizEngine.match(a,QuizEngine.profile(a,session)).id,
                QuizEngine.match(b,QuizEngine.profile(b,session)).id)
        }
    }

    @Test fun translatedAndUntranslatedFieldsAreIndependent() {
        for (u in translated.universes) {
            assertEquals(finnish.getValue("${u.id}.title"),u.title.inLanguage("fi-FI"))
            val c = u.characters.first()
            assertEquals(finnish["${c.id}.biography"] ?: c.biography.en,c.biography.inLanguage("fi"))
            assertEquals(original.character(c.id)!!.biography.ru,c.biography.inLanguage("ru"))
            assertEquals(c.biography.en,c.biography.inLanguage("unknown"))
        }
        for (id in listOf("aliens","robots","wizards")) {
            val u = translated.universe(id)
            assertTrue(u.characters.all { "fi" in it.biography.extra })
            assertTrue(u.questions.all { "fi" in it.text.extra && it.answers.all { answer -> "fi" in answer.text.extra } })
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownContentKeyRejected() {
        CatalogLocalization.withPacks(original,mapOf("fi" to mapOf("unknown.id" to "Test")),setOf("en","ru"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankTranslationRejected() {
        val key = "${original.universes.first().id}.title"
        CatalogLocalization.withPacks(original,mapOf("fi" to mapOf(key to " ")),setOf("en","ru"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun incompleteContentCannotBecomeActive() {
        CatalogLocalization.withPacks(original,mapOf("fi" to finnish),setOf("en","ru","fi"))
    }
}
