package fi.vladi.versome.game

import java.util.UUID
import kotlin.math.abs
import kotlin.random.Random

object QuizEngine {
    const val DIMENSIONS = 6
    fun newSession(catalog: Catalog, universe: Universe, seed: Int = Random.nextInt()): Session {
        require(universe.questions.size >= 7)
        require(catalog.universes.any { it == universe })
        val count = minOf(10, universe.questions.size)
        return Session(UUID.randomUUID().toString(), catalog.version, universe.id,
            universe.questions.shuffled(Random(seed)).take(count).map { it.id }, seed = seed)
    }

    /** Additive catalog updates retain the IDs and weights of saved questions. */
    fun canResume(catalog: Catalog, session: Session): Boolean {
        if (session.catalogVersion !in 1..catalog.version || session.questionIds.size !in 7..12 ||
            session.questionIds.distinct().size != session.questionIds.size ||
            session.answers.size > session.questionIds.size) return false
        val universe = catalog.universes.find { it.id == session.universeId } ?: return false
        val qs = session.questionIds.map { id -> universe.questions.find { it.id == id } ?: return false }
        return qs.zip(session.answers).all { (q, answerId) -> q.answers.any { it.id == answerId } }
    }

    fun questions(universe: Universe, session: Session): List<Question> =
        session.questionIds.map { id ->
            require(session.universeId == universe.id)
            universe.questions.first { it.id == id }
        }

    fun displayedAnswers(question: Question, session: Session): List<Answer> =
        question.answers.shuffled(Random(session.seed xor question.id.hashCode()))

    fun append(universe: Universe, session: Session, answerId: String): Session {
        require(session.answers.size < session.questionIds.size)
        val question = questions(universe, session)[session.answers.size]
        require(question.answers.any { it.id == answerId })
        return session.copy(answers = session.answers + answerId)
    }

    /** Edits the active session only; completed and already persisted results are immutable. */
    fun undoLast(session: Session): Session {
        require(session.answers.isNotEmpty() && session.answers.size < session.questionIds.size)
        return session.copy(answers = session.answers.dropLast(1))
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
        require(profile.size == DIMENSIONS && profile.all { it in 0..100 } && universe.characters.isNotEmpty())
        require(universe.characters.all { it.traits.size == DIMENSIONS && it.traits.all { value -> value in 0..100 } })
        fun distance(c: Character) = c.traits.zip(profile).sumOf { (a,b) -> abs(a-b) }
        // Rarity is a fit requirement, never a random roll or an advertising gate.
        fun threshold(c: Character) = when (c.rarity) {
            "legendary" -> 100
            "epic" -> 180
            "rare" -> 250
            else -> 600
        }
        val eligible = universe.characters.filter { distance(it) <= threshold(it) }
        require(eligible.isNotEmpty()) { "No eligible character; catalog must provide a fallback character" }
        val ordered = eligible.sortedWith(compareBy<Character> { distance(it) }.thenBy { it.id })
        val best = ordered.first()
        // Prefer a new card only within the narrow near-tie band (2 total points out of 600).
        return ordered.firstOrNull { it.id !in unlocked && distance(it) <= distance(best) + 2 } ?: best
    }
}
