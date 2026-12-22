package fi.vladi.versome.game

import fi.vladi.versome.i18n.TextKey

import java.time.LocalDate
import kotlin.math.abs
import fi.vladi.versome.data.ResultRow

data class DailyCharacter(val universe: Universe, val character: Character)
data class CollectionProgress(val universe: Universe, val collected: Int)
data class Achievement(val id: String, val title: TextKey, val description: TextKey, val unlocked: Boolean)
data class Pairing(val score: Int, val story: TextKey)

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
        fun badge(id: String, title: TextKey, description: TextKey, unlocked: Boolean) =
            Achievement(id, title, description, unlocked)
        return listOf(
            badge("first", TextKey.ACH_FIRST_TITLE, TextKey.ACH_FIRST_DETAIL, results.isNotEmpty()),
            badge("trio", TextKey.ACH_TRIO_TITLE, TextKey.ACH_TRIO_DETAIL, cards.size >= 3),
            badge("five_tests", TextKey.ACH_FIVE_TESTS_TITLE, TextKey.ACH_FIVE_TESTS_DETAIL, results.size >= 5),
            badge("rare", TextKey.ACH_RARE_TITLE, TextKey.ACH_RARE_DETAIL, cards.any { it.rarity == "rare" }),
            badge("epic", TextKey.ACH_EPIC_TITLE, TextKey.ACH_EPIC_DETAIL, cards.any { it.rarity == "epic" }),
            badge("legend", TextKey.ACH_LEGEND_TITLE, TextKey.ACH_LEGEND_DETAIL, cards.any { it.rarity == "legendary" }),
            badge("set", TextKey.ACH_SET_TITLE, TextKey.ACH_SET_DETAIL, progress.any { it.universe.characters.isNotEmpty() && it.collected == it.universe.characters.size }),
            badge("traveler", TextKey.ACH_TRAVELER_TITLE, TextKey.ACH_TRAVELER_DETAIL, progress.isNotEmpty() && progress.all { it.collected > 0 })
        )
    }

    /** Fictional character-to-character game comparison, never a score about people. */
    fun pair(a: Character, b: Character): Pairing {
        require(a.id != b.id && a.traits.size == 6 && b.traits.size == 6)
        val averageDifference = a.traits.zip(b.traits).sumOf { (x,y) -> abs(x-y) } / 6
        val score = (100-averageDifference).coerceIn(0,100)
        val story = when {
            score >= 80 -> TextKey.PAIRING_STORY_1
            score >= 60 -> TextKey.PAIRING_STORY_2
            score >= 40 -> TextKey.PAIRING_STORY_3
            else -> TextKey.PAIRING_STORY_4
        }
        return Pairing(score,story)
    }
}
