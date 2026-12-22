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
            for ((index, c) in u.characters.withIndex()) {
                var session = QuizEngine.newSession(catalog,u,42)
                for (q in QuizEngine.questions(u,session)) session = QuizEngine.append(u,session,q.answers[index].id)
                val profile = QuizEngine.profile(u,session)
                assertTrue(profile.all { it in 0..100 })
                assertEquals(c.id, QuizEngine.match(u, profile).id)
            }
        }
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
