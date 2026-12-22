package fi.vladi.versome.game

import fi.vladi.versome.data.ResultRow
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.UUID

class CollectionFeaturesTest {
    private val catalog: Catalog by lazy {
        val file = listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private fun result(u: Universe,c: Character) =
        ResultRow(UUID.randomUUID().toString(),u.id,c.id,"1,2,3,4,5,6",1700000000000L,catalog.version)
    @Test fun dailyStableAndCyclesThroughEntireCatalog() {
        val day = LocalDate.of(2026,1,1)
        assertEquals(CollectionFeatures.daily(catalog,day),CollectionFeatures.daily(catalog,day))
        val count = catalog.universes.sumOf { it.characters.size }
        val cycle = (0 until count).map { CollectionFeatures.daily(catalog,day.plusDays(it.toLong()))!!.character.id }
        assertEquals(count,cycle.distinct().size)
    }
    @Test fun comparisonIsSymmetricAndBounded() {
        val all = catalog.universes.flatMap { it.characters }
        for(a in all) for(b in all.filter { it.id != a.id }) {
            val p = CollectionFeatures.pair(a,b)
            assertEquals(p,CollectionFeatures.pair(b,a))
            assertTrue(p.score in 0..100)
        }
    }
    @Test fun repeatedResultsDoNotDuplicateCollection() {
        val u = catalog.universes.first()
        val c = u.characters.first()
        val rows = List(3) { result(u,c) }
        assertEquals(1,CollectionFeatures.unlocked(catalog,rows).size)
        assertEquals(1,CollectionFeatures.progress(catalog,rows).first().collected)
        assertTrue(CollectionFeatures.achievements(catalog,rows).first { it.id=="first" }.unlocked)
        assertFalse(CollectionFeatures.achievements(catalog,rows).first { it.id=="trio" }.unlocked)
    }
}
