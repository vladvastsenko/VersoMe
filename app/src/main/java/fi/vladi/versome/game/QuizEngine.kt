package fi.vladi.versome.game

import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

object QuizEngine {
    const val DIMENSIONS = 6
    fun newSession(catalog: Catalog, universe: Universe, seed: Int = Random.nextInt()): Session {
        require(universe.questions.size >= 7)
        val count = minOf(10, universe.questions.size)
        return Session(UUID.randomUUID().toString(), catalog.version, universe.id,
            universe.questions.shuffled(Random(seed)).take(count).map { it.id }, seed = seed)
    }

    fun questions(universe: Universe, session: Session): List<Question> =
        session.questionIds.map { id -> universe.questions.first { it.id == id } }

    fun displayedAnswers(question: Question, session: Session): List<Answer> =
        question.answers.shuffled(Random(session.seed xor question.id.hashCode()))

    fun append(universe: Universe, session: Session, answerId: String): Session {
        require(session.answers.size < session.questionIds.size)
        val question = questions(universe, session)[session.answers.size]
        require(question.answers.any { it.id == answerId })
        return session.copy(answers = session.answers + answerId)
    }

    fun profile(universe: Universe, session: Session): List<Int> {
        val questions = questions(universe, session)
        require(questions.isNotEmpty() && session.answers.size == questions.size)
        val chosen = questions.zip(session.answers).map { (q, id) -> q.answers.first { it.id == id } }
        return List(DIMENSIONS) { i ->
            val lower = questions.sumOf { q -> q.answers.minOf { it.weights[i] } }
            val upper = questions.sumOf { q -> q.answers.maxOf { it.weights[i] } }
            val score = chosen.sumOf { it.weights[i] }
            if (upper == lower) 50 else ((score - lower) * 100.0 / (upper - lower)).toInt().coerceIn(0, 100)
        }
    }

    fun match(universe: Universe, profile: List<Int>, unlocked: Set<String> = emptySet()): Character {
        require(profile.size == DIMENSIONS && universe.characters.isNotEmpty())
        fun distance(c: Character) = c.traits.zip(profile).sumOf { (a,b) -> abs(a-b) }
        // Rarity is a fit requirement, never a random roll or an advertising gate.
        fun threshold(c: Character) = when (c.rarity) {
            "legendary" -> 100
            "epic" -> 180
            "rare" -> 250
            else -> 600
        }
        val eligible = universe.characters.filter { distance(it) <= threshold(it) }
        val ordered = eligible.ifEmpty { universe.characters }.sortedWith(compareBy<Character> { distance(it) }.thenBy { it.id })
        val best = ordered.first()
        // Prefer a new card only within the narrow near-tie band (2 total points out of 600).
        return ordered.firstOrNull { it.id !in unlocked && distance(it) <= distance(best) + 2 } ?: best
    }
}
