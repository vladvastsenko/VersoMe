package fi.vladi.versome.data

import fi.vladi.versome.export.ComicBookEdition
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.quest.QuestEngine
import fi.vladi.versome.quest.QuestSeries
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class BookDraftTest {
    private val catalog by lazy {
        val file=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first{it.isFile}
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private val world get()=catalog.universes.first()
    private val character get()=world.characters.first()
    private fun result()=ResultRow(UUID.randomUUID().toString(),world.id,character.id,"10,20,30,40,50,60",1700000000000L,catalog.version)
    private fun run(r:ResultRow,path:String="inspect,decode,repair",time:Long=1700000000001L)=
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,QuestSeries.episodes.first().id,path,time)

    @Test fun archivedAlternativesAreDistinctAndMustBelongToExactHero() {
        val r=result();val a=run(r);val b=run(r,"inspect,decode,broadcast")
        val partial=run(r,"inspect");val foreign=run(result())
        val all=listOf(a,b,partial,foreign)
        val draft=BookDraft(r.id).withChapters(r,all,listOf(b.id,a.id,partial.id,foreign.id,b.id))
        assertEquals(listOf(b,a),draft.selectedRuns(r,all))
        assertTrue(draft.validFor(r,all))
        assertFalse(draft.copy(chapterIds=foreign.id,coverRunId=foreign.id).validFor(r,all))
        assertFalse(draft.copy(chapterIds=partial.id,coverRunId=partial.id).validFor(r,all))
        assertFalse(draft.copy(chapterIds=b.id+","+b.id).validFor(r,all))
    }

    @Test fun coverRemainsAttachedToArchivedChapterAndRepairsWhenRemoved() {
        val r=result();val a=run(r);val b=run(r,"inspect,decode,broadcast");val all=listOf(a,b)
        val draft=BookDraft(r.id).withChapters(r,all,listOf(a.id,b.id)).copy(coverRunId=b.id,coverPanel=3)
        val reordered=draft.withChapters(r,all,listOf(b.id,a.id))
        assertEquals(b.id,reordered.coverRunId);assertEquals(3,reordered.coverPanel)
        val removed=reordered.reconcile(r,listOf(a))
        assertEquals(listOf(a.id),removed.ids());assertEquals(a.id,removed.coverRunId);assertEquals(0,removed.coverPanel)
        val empty=removed.reconcile(r,emptyList())
        assertNull(empty.coverRunId);assertTrue(empty.validFor(r,emptyList()))
    }

    @Test fun chapterLimitAndTitleValidation() {
        val r=result();val runs=List(8){run(r,time=1700000000001L+it)}
        val draft=BookDraft(r.id).withChapters(r,runs,runs.map{it.id})
        assertEquals(6,draft.ids().size)
        assertFalse(draft.copy(coverPanel=99).validFor(r,runs))
        assertFalse(draft.copy(title="x".repeat(65)).validFor(r,runs))
        assertFalse(draft.copy(title="line\nline").validFor(r,runs))
        assertFalse(draft.copy(theme="unknown").validFor(r,runs))
    }

    @Test fun customBookAllowsAlternateEndingsButChecksCover() {
        val q=QuestSeries.episodes.first()
        val a=ComicRequest(world.id,character,null,q,"inspect,decode,repair","ru")
        val b=a.copy(path="inspect,decode,broadcast")
        val edition=ComicBookEdition("Моя история",BookCoverTheme.AURORA,1,3)
        assertEquals(listOf(b,a),ComicBookRequest(listOf(b,a),false,edition).chapters)
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(b,a),true,edition)}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(b,a),false,edition.copy(coverPanel=4))}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(b,a),false,edition.copy(coverChapter=2))}
    }

    @Test fun backupPreservesDraftAndRejectsBrokenReferences() {
        val r=result();val a=run(r);val b=run(r,"inspect,decode,broadcast")
        val draft=BookDraft(r.id).withChapters(r,listOf(a,b),listOf(b.id,a.id)).copy(
            title="My adventure",theme=BookCoverTheme.PAPER.id,coverPanel=3,includeAvatar=false)
        val payload=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000002L,
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(a,b),bookDrafts=listOf(draft))
        assertEquals(payload,BackupCodec.decode(BackupCodec.encode(payload,catalog).toByteArray(),catalog))
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(schemaVersion=5),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(adventures=listOf(a)),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(bookDrafts=listOf(draft,draft)),catalog)}
    }

    @Test fun multipleEditionsForOneHeroHaveStableSeparateIdentity() {
        val r=result();val a=run(r);val b=run(r,"inspect,decode,broadcast")
        val original=BookDraft(r.id).withChapters(r,listOf(a,b),listOf(a.id)).copy(title="First")
        val second=original.asNewEdition().withChapters(r,listOf(a,b),listOf(b.id)).copy(title="Second",updatedAt=1700000000003L)
        assertNotEquals(original.bookId,second.bookId)
        assertEquals(original.resultId,second.resultId)
        assertEquals(listOf(a),original.selectedRuns(r,listOf(a,b)))
        assertEquals(listOf(b),second.selectedRuns(r,listOf(a,b)))
        val payload=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000004L,
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(a,b),bookDrafts=listOf(original,second))
        assertEquals(payload,BackupCodec.decode(BackupCodec.encode(payload,catalog).toByteArray(),catalog))
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(schemaVersion=6),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(bookDrafts=listOf(original,second.copy(bookId=original.bookId))),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(bookDrafts=listOf(second.copy(updatedAt=-1L))),catalog)}
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(payload.copy(bookDrafts=listOf(second.copy(bookId="bad"))),catalog)}
    }

    @Test fun legacySchemaSixDraftUsesOriginalResultIdAsEditionKey() {
        val r=result();val a=run(r)
        val legacy=BookDraft(r.id).withChapters(r,listOf(a),listOf(a.id)).copy(title="Legacy")
        val payload=CollectionBackup(schemaVersion=6,catalogVersion=catalog.version,exportedAt=1700000000002L,
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(a),bookDrafts=listOf(legacy))
        // Original v6 did not serialize these two fields.
        val oldJson=BackupCodec.encode(payload,catalog)
            .replace(",\"bookId\":\"${r.id}\"","").replace(",\"updatedAt\":0","")
        val restored=BackupCodec.decode(oldJson.toByteArray(),catalog).bookDrafts.single()
        assertEquals(r.id,restored.bookId)
        assertEquals(0L,restored.updatedAt)
        assertEquals(legacy,restored)
        assertEquals(legacy.bookId,restored.reconcile(r,emptyList()).bookId)
    }
}
