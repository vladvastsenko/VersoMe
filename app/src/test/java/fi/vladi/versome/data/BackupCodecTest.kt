package fi.vladi.versome.data

import fi.vladi.versome.game.Catalog
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class BackupCodecTest {
    private val catalog: Catalog by lazy {
        val file = listOf(File("src/main/assets/catalog.json"), File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private fun payload(): CollectionBackup {
        val u = catalog.universes.first()
        val r = BackupResult(UUID.randomUUID().toString(),u.id,u.characters.first().id,"10,20,30,40,50,60",1700000000000L,catalog.version)
        return CollectionBackup(catalogVersion = catalog.version,exportedAt = 1700000000000L,results = listOf(r))
    }
    @Test fun roundTripPreservesCollection() {
        val p = payload()
        assertEquals(p,BackupCodec.decode(BackupCodec.encode(p,catalog).toByteArray(),catalog))
    }
    @Test fun emptyCollectionIsValid() {
        val p = payload().copy(results = emptyList())
        assertEquals(p,BackupCodec.decode(BackupCodec.encode(p,catalog).toByteArray(),catalog))
    }
    @Test fun rejectsUnknownCharacter() {
        val p = payload()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(p.copy(results=listOf(p.results.first().copy(characterId="unknown"))),catalog) }
    }
    @Test fun rejectsDuplicateResult() {
        val p = payload()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(p.copy(results=p.results+p.results),catalog) }
    }
    @Test fun rejectsOutOfRangeStatistics() {
        val p = payload()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(p.copy(results=listOf(p.results.first().copy(profile="100,100,100,100,100,101"))),catalog) }
    }
    @Test fun rejectsNewerSchemaOrCatalog() {
        val p = payload()
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(p.copy(schemaVersion=999),catalog) }
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.validate(p.copy(catalogVersion=catalog.version+1),catalog) }
    }
    @Test fun rejectsOversizedFile() {
        assertThrows(IllegalArgumentException::class.java) { BackupCodec.decode(ByteArray(BackupCodec.MAX_BYTES+1),catalog) }
    }
}
