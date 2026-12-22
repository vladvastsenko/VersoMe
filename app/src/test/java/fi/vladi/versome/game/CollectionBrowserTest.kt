package fi.vladi.versome.game

import fi.vladi.versome.data.ResultRow
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class CollectionBrowserTest {
    private val catalog by lazy {
        val file=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private val u get() = catalog.universes.first()
    private fun row(character: Character, time: Long, world: String = u.id) =
        ResultRow(UUID.randomUUID().toString(),world,character.id,"1,2,3,4,5,6",time,catalog.version)

    @Test fun collectionsDeduplicateAndUseNewestResult() {
        val c=u.characters.first()
        val oldest=row(c,100L)
        val latest=row(c,200L)
        val entries=CollectionBrowser.entries(catalog,listOf(oldest,latest,latest),setOf(c.id))
        val opened=entries.single{it.opened}
        assertEquals(latest,opened.latest)
        assertEquals(2,opened.visits)
        assertTrue(opened.favorite)
        assertEquals(catalog.universes.sumOf{it.characters.size},entries.size)
    }
    @Test fun searchNeverLeaksNamesOfLockedCharacters() {
        val unlocked=u.characters[0]
        val locked=u.characters[1]
        val entries=CollectionBrowser.entries(catalog,listOf(row(unlocked,100)),setOf(locked.id))
        val result=CollectionBrowser.filter(entries,CollectionMode.ALL,null,null,locked.name,CollectionOrder.NAME,"ru")
        assertTrue(result.none{!it.opened})
        assertFalse(entries.first{it.character.id==locked.id}.favorite)
        assertTrue(CollectionBrowser.filter(entries,CollectionMode.FAVORITES,null,null,"",CollectionOrder.RECENT,"en").isEmpty())
    }
    @Test fun localizedSearchAndCombinedFilters() {
        val c=u.characters.first()
        val entries=CollectionBrowser.entries(catalog,listOf(row(c,200)),setOf(c.id))
        val match=CollectionBrowser.filter(entries,CollectionMode.FAVORITES,u.id,c.rarity,c.type.ru.uppercase(),CollectionOrder.NAME,"ru")
        assertEquals(listOf(c.id),match.map{it.character.id})
        val other=catalog.universes.last()
        assertTrue(CollectionBrowser.filter(entries,CollectionMode.OPENED,other.id,null,"",CollectionOrder.RECENT,"en").isEmpty())
    }
    @Test fun historyKeepsRepeatedTestsButNotInvalidRows() {
        val c=u.characters.first()
        val newer=row(c,200)
        val older=row(c,100)
        val wrongWorld=row(c,300,catalog.universes.last().id)
        assertEquals(listOf(newer,older),CollectionBrowser.history(catalog,listOf(older,newer,wrongWorld,newer),u.id,c.name,"en"))
    }
}
