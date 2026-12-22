package fi.vladi.versome.game

import fi.vladi.versome.data.ResultRow
import java.text.Normalizer
import java.util.Locale

enum class CollectionMode { OPENED, ALL, FAVORITES }
enum class CollectionOrder { RECENT, NAME, RARITY }

data class CollectionEntry(val universe: Universe, val character: Character, val latest: ResultRow?, val visits: Int, val favorite: Boolean) {
    val opened get() = latest != null
}

/** The catalog is immutable. Results and favorites are independent, local user state. */
object CollectionBrowser {
    private val rarityOrder = mapOf("legendary" to 0, "epic" to 1, "rare" to 2, "common" to 3)
    private fun fold(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    private val newest = compareByDescending<ResultRow> { it.createdAt }.thenBy { it.id }

    fun entries(catalog: Catalog, results: List<ResultRow>, favorites: Set<String>): List<CollectionEntry> {
        val byCharacter = results.groupBy { it.characterId }
        return catalog.universes.flatMap { u ->
            u.characters.map { c ->
                val valid = byCharacter[c.id].orEmpty().filter { it.universeId == u.id }.distinctBy { it.id }
                CollectionEntry(u, c, valid.sortedWith(newest).firstOrNull(), valid.size, c.id in favorites && valid.isNotEmpty())
            }
        }
    }

    fun filter(entries: List<CollectionEntry>, mode: CollectionMode, universe: String?, rarity: String?,
               query: String, order: CollectionOrder, language: String): List<CollectionEntry> {
        val terms = fold(query.trim()).split(Regex("\\s+")).filter { it.isNotBlank() }
        val visible = entries.filter { e ->
            (mode == CollectionMode.ALL || (e.opened && (mode != CollectionMode.FAVORITES || e.favorite))) &&
                (universe == null || e.universe.id == universe) &&
                (rarity == null || e.character.rarity == rarity) &&
                (terms.isEmpty() || (e.opened && terms.all { term -> searchable(e, language).contains(term) }))
        }
        // Locked cards remain anonymous: never sort by hidden names (or search hidden stories).
        val fallback = compareBy<CollectionEntry> { it.universe.id }.thenBy { it.character.id }
        val comparator = when(order) {
            CollectionOrder.RECENT -> compareByDescending<CollectionEntry> { it.latest?.createdAt ?: Long.MIN_VALUE }
            CollectionOrder.NAME -> compareBy<CollectionEntry> { if(it.opened) fold(it.character.name) else "" }
            CollectionOrder.RARITY -> compareBy<CollectionEntry> { rarityOrder[it.character.rarity] ?: Int.MAX_VALUE }
        }
        return visible.sortedWith(compareByDescending<CollectionEntry> { it.opened }.then(comparator).then(fallback))
    }

    private fun searchable(e: CollectionEntry, language: String): String = fold(listOf(
        e.character.name, e.character.type.inLanguage(language), e.character.origin.inLanguage(language),
        e.universe.title.inLanguage(language), e.character.type.en, e.character.type.ru,
        e.character.origin.en, e.character.origin.ru, e.universe.title.en, e.universe.title.ru
    ).joinToString(" "))

    fun history(catalog: Catalog, results: List<ResultRow>, universe: String?, query: String, language: String): List<ResultRow> {
        val matching = filter(entries(catalog,results,emptySet()), CollectionMode.OPENED, universe, null, query, CollectionOrder.RECENT, language)
            .map { it.character.id to it.universe.id }.toSet()
        return results.filter { (it.characterId to it.universeId) in matching }.distinctBy { it.id }.sortedWith(newest)
    }
}
