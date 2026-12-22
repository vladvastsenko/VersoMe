package fi.vladi.versome.game

import java.time.LocalDate
import kotlin.math.abs
import fi.vladi.versome.data.ResultRow

data class DailyCharacter(val universe: Universe, val character: Character)
data class CollectionProgress(val universe: Universe, val collected: Int)
data class Achievement(val id: String, val title: LocalText, val description: LocalText, val unlocked: Boolean)
data class Pairing(val score: Int, val story: LocalText)

object CollectionFeatures {
    fun daily(catalog: Catalog, date: LocalDate): DailyCharacter? {
        val all = catalog.universes.sortedBy { it.id }.flatMap { u -> u.characters.sortedBy { it.id }.map { DailyCharacter(u,it) } }
        if (all.isEmpty()) return null
        return all[Math.floorMod(date.toEpochDay(), all.size.toLong()).toInt()]
    }

    fun unlocked(catalog: Catalog, results: List<ResultRow>) = results.distinctBy { it.characterId }.mapNotNull { catalog.character(it.characterId) }
    fun progress(catalog: Catalog, results: List<ResultRow>): List<CollectionProgress> {
        val unlockedIds = results.map { it.characterId }.toSet()
        return catalog.universes.map { universe -> CollectionProgress(universe, universe.characters.count { it.id in unlockedIds }) }
    }

    fun achievements(catalog: Catalog, results: List<ResultRow>): List<Achievement> {
        val cards = unlocked(catalog,results)
        val progress = progress(catalog,results)
        fun badge(id: String, en: String, ru: String, detailEn: String, detailRu: String, unlocked: Boolean) =
            Achievement(id, LocalText(en,ru), LocalText(detailEn,detailRu), unlocked)
        return listOf(
            badge("first", "First portal", "Первый портал", "Complete one test.", "Пройди один тест.", results.isNotEmpty()),
            badge("trio", "Three selves", "Три версии себя", "Collect three different characters.", "Собери трёх разных персонажей.", cards.size >= 3),
            badge("five_tests", "Portal regular", "Завсегдатай портала", "Complete five tests.", "Пройди пять тестов.", results.size >= 5),
            badge("rare", "Rare encounter", "Редкая встреча", "Discover a rare character.", "Открой редкого персонажа.", cards.any { it.rarity == "rare" }),
            badge("epic", "Epic expedition", "Эпическая экспедиция", "Discover an epic character.", "Открой эпического персонажа.", cards.any { it.rarity == "epic" }),
            badge("legend", "Living legend", "Живая легенда", "Discover a legendary character.", "Открой легендарного персонажа.", cards.any { it.rarity == "legendary" }),
            badge("set", "Completed world", "Собранная вселенная", "Collect every card in one world.", "Собери все карточки одной вселенной.", progress.any { it.universe.characters.isNotEmpty() && it.collected == it.universe.characters.size }),
            badge("traveler", "Multiverse traveler", "Путешественник мультивселенной", "Collect cards in every available world.", "Собери карточки каждой доступной вселенной.", progress.isNotEmpty() && progress.all { it.collected > 0 })
        )
    }

    /** Fictional character-to-character game comparison, never a score about people. */
    fun pair(a: Character, b: Character): Pairing {
        require(a.id != b.id && a.traits.size == 6 && b.traits.size == 6)
        val averageDifference = a.traits.zip(b.traits).sumOf { (x,y) -> abs(x-y) } / 6
        val score = (100-averageDifference).coerceIn(0,100)
        val story = when {
            score >= 80 -> LocalText("They would plan a galactic road trip and agree on almost everything — except who gets the window seat.",
                "Они отлично спланируют галактическое путешествие и согласятся почти во всём — кроме места у окна.")
            score >= 60 -> LocalText("One brings the map, the other brings snacks. The destination is still under negotiation.",
                "Один берёт карту, второй — закуски. Куда лететь, они ещё обсуждают.")
            score >= 40 -> LocalText("Their spaceship has two steering wheels. Somehow, they both arrive at the same place.",
                "У их корабля два руля. Каким-то чудом оба прибывают в одно место.")
            else -> LocalText("One opens a portal, the other closes it. Together they accidentally invent a revolving door.",
                "Один открывает портал, другой — закрывает. Вместе они случайно изобретают вращающуюся дверь.")
        }
        return Pairing(score,story)
    }
}
