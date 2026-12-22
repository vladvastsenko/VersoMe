package fi.vladi.versome.game

import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import fi.vladi.versome.avatar.Appearance

/** Existing catalogs keep their flat {"en": ...,"ru": ...} structure.
 * Additional locales can be supplied without changing the model or stable IDs. */
@Serializable(with = LocalTextSerializer::class)
data class LocalText(val en: String, val ru: String, val extra: Map<String,String> = emptyMap()) {
    init { require(en.isNotBlank() && ru.isNotBlank() && extra.keys.all { it in Languages.target && it !in setOf("en","ru") } && extra.values.all { it.isNotBlank() }) }
    fun inLanguage(language: String): String = when(val normalized = Languages.normalize(language)) {
        "ru" -> ru
        "en" -> en
        else -> extra[normalized] ?: en
    }
}
object LocalTextSerializer : KSerializer<LocalText> {
    private val map = MapSerializer(String.serializer(), String.serializer())
    override val descriptor = map.descriptor
    override fun deserialize(decoder: Decoder): LocalText {
        val fields = decoder.decodeSerializableValue(map)
        return LocalText(fields.getValue("en"),fields.getValue("ru"),fields - setOf("en","ru"))
    }
    override fun serialize(encoder: Encoder, value: LocalText) {
        encoder.encodeSerializableValue(map, mapOf("en" to value.en,"ru" to value.ru)+value.extra)
    }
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
