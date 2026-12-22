package fi.vladi.versome.data

import fi.vladi.versome.game.Catalog
import fi.vladi.versome.avatar.*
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
    @Test fun oldBackupWithoutAvatarRemainsReadable() {
        val p=payload().copy(schemaVersion=1)
        val oldJson=Json.encodeToString(CollectionBackup.serializer(),p)
        val decoded=BackupCodec.decode(oldJson.toByteArray(),catalog)
        assertEquals(1,decoded.schemaVersion)
        assertNull(decoded.results.first().toRow().appearanceSnapshot)
    }
    @Test fun portableAvatarRequiresOptInAndCorrectCharacter() {
        val p=payload()
        val r=p.results.first()
        val scene=AvatarScenes.create(r.universeId,r.characterId,Appearance(hair=Hair.WAVY))
        val personalized=r.copy(appearance=scene)
        val roundtrip=BackupCodec.decode(BackupCodec.encode(p.copy(results=listOf(personalized)),catalog).toByteArray(),catalog)
        val row=roundtrip.results.first().toRow()
        assertEquals(scene,row.avatarScene())
        assertNull(BackupResult.fromRow(row).appearance)
        assertEquals(scene,BackupResult.fromRow(row,true).appearance)
        assertThrows(IllegalArgumentException::class.java){
            BackupCodec.validate(p.copy(results=listOf(r.copy(appearance=scene.copy(characterId="wrong")))),catalog)
        }
        assertThrows(IllegalArgumentException::class.java){
            BackupCodec.validate(p.copy(schemaVersion=1,results=listOf(personalized)),catalog)
        }
    }
    @Test fun schemaThreeFavoritesAndReusableAvatarRoundTrip() {
        val p=payload()
        val favorite=p.results.single().characterId
        val custom=Appearance(hair=Hair.CURLY,eyeColor=EyeColor.GREEN)
        val extended=p.copy(favorites=listOf(favorite),savedAppearance=custom)
        assertEquals(extended,BackupCodec.decode(BackupCodec.encode(extended,catalog).toByteArray(),catalog))
        val r=p.results.single()
        val snapshot=AvatarScenes.create(r.universeId,r.characterId,custom)
        assertNull(r.copy(appearance=snapshot).toRow(includeAppearance=false).appearanceSnapshot)
    }
    @Test fun rejectsFavoritesWithoutOwnedCardAndNewFieldsInOldArchives() {
        val p=payload()
        val favorite=p.results.single().characterId
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(p.copy(favorites=listOf("not-a-card")),catalog)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(p.copy(favorites=listOf(favorite,favorite)),catalog)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(p.copy(schemaVersion=2,favorites=listOf(favorite)),catalog)
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupCodec.validate(p.copy(schemaVersion=2,savedAppearance=Appearance()),catalog)
        }
    }
    @Test fun adventuresArePortableWithoutExtraPersonalData() {
        val p=payload()
        val r=p.results.single()
        val quest=fi.vladi.versome.quest.QuestEngine.quests.first()
        val adventure=QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,quest.id,
            quest.node("start").choices.first().id,1700000000000L)
        val withQuest=p.copy(adventures=listOf(adventure))
        assertEquals(withQuest,BackupCodec.decode(BackupCodec.encode(withQuest,catalog).toByteArray(),catalog))
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(withQuest.copy(schemaVersion=3),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(withQuest.copy(adventures=listOf(adventure.copy(path="unknown"))),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(withQuest.copy(adventures=listOf(adventure.copy(resultId=UUID.randomUUID().toString()))),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(withQuest.copy(adventures=listOf(adventure,adventure)),catalog)}
    }
}
