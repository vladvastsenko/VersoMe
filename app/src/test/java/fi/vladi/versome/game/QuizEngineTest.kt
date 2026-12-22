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

    @Test fun catalogIntegrity() {
        assertEquals(catalog.universes.size, catalog.universes.map { it.id }.toSet().size)
        val characters = catalog.universes.flatMap { it.characters }
        assertEquals(characters.size, characters.map { it.id }.toSet().size)
        for (u in catalog.universes) {
            assertTrue(u.characters.any { it.rarity == "common" })
            assertEquals(u.questions.size, u.questions.map { it.id }.toSet().size)
            for (c in u.characters) {
                assertTrue(c.rarity in setOf("common", "rare", "epic", "legendary"))
                assertEquals(6, c.traits.size)
                assertTrue(c.traits.all { it in 0..100 })
            }
            for (q in u.questions) {
                assertEquals(4, q.answers.size)
                assertEquals(4, q.answers.map { it.id }.toSet().size)
                assertTrue(q.answers.all { it.weights.size == 6 })
            }
        }
    }

    @Test fun damagedSessionsCannotResume() {
        val u = catalog.universes.first()
        val s = QuizEngine.newSession(catalog, u, 42)
        assertFalse(QuizEngine.canResume(catalog, s.copy(universeId = "missing")))
        assertFalse(QuizEngine.canResume(catalog, s.copy(questionIds = List(10) { s.questionIds.first() })))
        assertFalse(QuizEngine.canResume(catalog, s.copy(answers = List(11) { "invalid" })))
        assertFalse(QuizEngine.canResume(catalog, s.copy(questionIds = s.questionIds.dropLast(1) + "missing")))
    }

    @Test fun rarityGateHoldsAtProfileExtremes() {
        for (u in catalog.universes) for (mask in 0 until 64) {
            val p = List(6) { if ((mask and (1 shl it)) == 0) 0 else 100 }
            val c = QuizEngine.match(u, p)
            val distance = c.traits.zip(p).sumOf { (a,b) -> kotlin.math.abs(a-b) }
            val limit = when(c.rarity) {
                "legendary" -> 100
                "epic" -> 180
                "rare" -> 250
                else -> 600
            }
            assertTrue(distance <= limit)
        }
    }
    @Test fun undoLastAnswerRetainsSessionAndOrder() {
        val u=catalog.universes.first()
        val original=QuizEngine.newSession(catalog,u,43).copy(appearance=fi.vladi.versome.avatar.Appearance())
        val first=QuizEngine.questions(u,original)[0]
        val answered=QuizEngine.append(u,original,first.answers[0].id)
        val undone=QuizEngine.undoLast(answered)
        assertEquals(original,undone)
        val revised=QuizEngine.append(u,undone,first.answers[1].id)
        assertEquals(listOf(first.answers[1].id),revised.answers)
        assertTrue(QuizEngine.canResume(catalog,revised))
        assertThrows(IllegalArgumentException::class.java){QuizEngine.undoLast(original)}
        var complete=original
        for(q in QuizEngine.questions(u,original))complete=QuizEngine.append(u,complete,q.answers.first().id)
        assertThrows(IllegalArgumentException::class.java){QuizEngine.undoLast(complete)}
    }
}
