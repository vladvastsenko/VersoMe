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
    private val translated = CatalogLocalization.withPacks(original, mapOf("fi" to finnish), Languages.active.keys)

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

    @Test fun allFinnishFieldsAndOriginalLanguagesArePreserved() {
        var count = 0
        fun verify(key: String, value: LocalText, base: LocalText) {
            assertEquals(finnish.getValue(key), value.inLanguage("fi-FI"))
            assertEquals(base.en,value.inLanguage("en"))
            assertEquals(base.ru,value.inLanguage("ru"))
            assertEquals(base.en,value.inLanguage("unknown"))
            count++
        }
        for ((u,base) in translated.universes.zip(original.universes)) {
            verify("${u.id}.title",u.title,base.title)
            for ((c,b) in u.characters.zip(base.characters)) {
                verify("${c.id}.type",c.type,b.type)
                verify("${c.id}.origin",c.origin,b.origin)
                verify("${c.id}.biography",c.biography,b.biography)
                verify("${c.id}.power",c.power,b.power)
                verify("${c.id}.strength",c.strength,b.strength)
                verify("${c.id}.weakness",c.weakness,b.weakness)
                verify("${c.id}.mission",c.mission,b.mission)
            }
            for ((q,b) in u.questions.zip(base.questions)) {
                verify("${q.id}.text",q.text,b.text)
                for ((a,ba) in q.answers.zip(b.answers)) verify("${a.id}.text",a.text,ba.text)
            }
        }
        assertEquals(finnish.size,count)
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
        CatalogLocalization.withPacks(original,mapOf("fi" to finnish.minus("${original.universes.first().id}.title")),setOf("en","ru","fi"))
    }
}
