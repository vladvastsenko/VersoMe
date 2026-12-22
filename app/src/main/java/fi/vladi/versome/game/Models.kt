package fi.vladi.versome.game

import kotlinx.serialization.Serializable
import fi.vladi.versome.avatar.Appearance

@Serializable
data class LocalText(val en: String, val ru: String) {
    fun inLanguage(language: String) = if (language == "ru") ru else en
}

@Serializable
data class Answer(val id: String, val text: LocalText, val weights: List<Int>)

@Serializable
data class Question(val id: String, val text: LocalText, val answers: List<Answer>)

@Serializable
data class Character(
    val id: String, val name: String, val symbol: String, val rarity: String,
    val type: LocalText, val origin: LocalText, val biography: LocalText,
    val power: LocalText, val strength: LocalText, val weakness: LocalText,
    val mission: LocalText, val traits: List<Int>
)

@Serializable
data class Universe(
    val id: String, val title: LocalText, val symbol: String, val color: String,
    val characters: List<Character>, val questions: List<Question>
)

@Serializable
data class Catalog(val version: Int, val universes: List<Universe>) {
    fun universe(id: String): Universe = universes.first { it.id == id }
    fun character(id: String): Character? = universes.flatMap { it.characters }.find { it.id == id }
}

@Serializable
data class Session(
    val id: String, val catalogVersion: Int, val universeId: String,
    val questionIds: List<String>, val answers: List<String> = emptyList(),
    val seed: Int,
    val appearance: Appearance? = null
)
