package fi.vladi.versome.game

import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class QuizEngineTest {
    private val catalog: Catalog by lazy {
        val file = listOf(File("src/main/assets/catalog.json"), File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(), file.readText())
    }

    @Test fun selectedQuestionsAreUniqueAndRepeatable() {
        for (u in catalog.universes) {
            val a = QuizEngine.newSession(catalog, u, 42)
            val b = QuizEngine.newSession(catalog, u, 42)
            assertEquals(10, a.questionIds.size)
            assertEquals(10, a.questionIds.toSet().size)
            assertEquals(a.questionIds, b.questionIds)
            for (q in QuizEngine.questions(u, a)) {
                assertEquals(q.answers.map { it.id }.toSet(), QuizEngine.displayedAnswers(q, a).map { it.id }.toSet())
                assertEquals(QuizEngine.displayedAnswers(q,a), QuizEngine.displayedAnswers(q,b))
            }
        }
    }

    @Test fun everyCharacterHasADeterministicPath() {
        for (u in catalog.universes) {
            val random = Random(1973)
            val found = mutableSetOf<String>()
            repeat(15000) {
                if (found.size != u.characters.size) {
                    var session = QuizEngine.newSession(catalog,u,random.nextInt())
                    for (q in QuizEngine.questions(u,session)) session = QuizEngine.append(u,session,q.answers.random(random).id)
                    found.add(QuizEngine.match(u,QuizEngine.profile(u,session)).id)
                }
            }
            assertEquals(u.characters.map { it.id }.toSet(),found)
        }
    }

    @Test fun additiveCatalogUpdateKeepsOldSession() {
        val u = catalog.universes.first()
        val session = QuizEngine.newSession(catalog,u,42).copy(catalogVersion=1)
        val answered = QuizEngine.append(u,session,QuizEngine.questions(u,session).first().answers.first().id)
        assertTrue(QuizEngine.canResume(catalog,answered))
        assertFalse(QuizEngine.canResume(catalog,answered.copy(answers=listOf("invalid"))))
        assertFalse(QuizEngine.canResume(catalog,session.copy(catalogVersion=catalog.version+1)))
    }

    @Test fun repeatableScoresAndValidRarity() {
        for (u in catalog.universes) {
            val random = Random(1973)
            repeat(1000) {
                var session = QuizEngine.newSession(catalog,u,random.nextInt())
                for (q in QuizEngine.questions(u,session)) session = QuizEngine.append(u,session,q.answers.random(random).id)
                val p = QuizEngine.profile(u,session)
                val match = QuizEngine.match(u,p)
                assertEquals(match,QuizEngine.match(u,p))
                assertTrue(p.all { it in 0..100 })
                assertTrue(match in u.characters)
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidAnswerCannotBeRecorded() {
        val u = catalog.universes.first()
        QuizEngine.append(u,QuizEngine.newSession(catalog,u,1),"invalid-answer")
    }
}
