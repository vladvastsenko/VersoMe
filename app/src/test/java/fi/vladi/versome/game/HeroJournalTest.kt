package fi.vladi.versome.game

import fi.vladi.versome.data.*
import fi.vladi.versome.quest.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.UUID

class HeroJournalTest {
    private val catalog by lazy{
        val file=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first{it.isFile}
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private val today=LocalDate.of(2026,12,23)
    private fun hero():ResultRow{
        val world=catalog.universes.first()
        return ResultRow(UUID.randomUUID().toString(),world.id,world.characters.first().id,
            "10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun run(r:ResultRow,quest:String,path:String,time:Long=1700000000001L)=
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,quest,path,time)

    @Test fun exactHeroOwnsOnlyTheirStoryInventoryMedalsAndBooks(){
        val r=hero();val other=hero() // same archetype, separate hero
        val first=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val alternate=run(r,"misaddressed-portal-v1","inspect,decode,broadcast",1700000000002L)
        val unfinished=run(r,CampaignAdventures.FIRST,"a",1700000000003L)
        val foreign=run(other,"missing-star-v1","search,collect,offer",1700000000004L)
        val invalid=first.copy(id=UUID.randomUUID().toString(),path="nonsense")
        val runs=listOf(first,alternate,unfinished,foreign,invalid,first)
        val a=BookDraft(r.id).withChapters(r,runs,listOf(first.id)).asNewEdition()
        val b=BookDraft(r.id).withChapters(r,runs,listOf(alternate.id)).asNewEdition()
        val c=BookDraft(other.id).withChapters(other,runs,listOf(foreign.id)).asNewEdition()
        val journal=HeroJournal.build(r,runs,listOf(a,b,c),today)
        assertEquals(2,journal.completedCount)
        assertEquals(1,journal.unfinishedCount)
        assertEquals(1,journal.progress.completedEpisodes.size)
        assertEquals(setOf(StoryReward.PIKO,StoryReward.FESTIVAL_BADGE),journal.progress.rewards)
        assertEquals(listOf(unfinished,alternate,first),journal.history)
        assertEquals(unfinished,journal.resume)
        assertEquals(setOf(a,b),journal.books.toSet())
        assertTrue(journal.achievements.single{it.id=="story_first"}.unlocked)
        assertFalse(journal.achievements.single{it.id=="story_series"}.unlocked)
        val foreignJournal=HeroJournal.build(other,runs,listOf(a,b,c),today)
        assertEquals(1,foreignJournal.completedCount)
        assertEquals(setOf(StoryReward.STAR_LANTERN),foreignJournal.progress.rewards)
        assertEquals(listOf(c),foreignJournal.books)
    }

    @Test fun recommendedAdventureRespectsDependenciesAndResumeUsesLatestUnfinishedRun(){
        val r=hero()
        val empty=HeroJournal.build(r,emptyList(),emptyList(),today)
        assertEquals("misaddressed-portal-v1",empty.suggested?.id)
        assertEquals(1,empty.progress.level)
        assertNull(empty.resume)
        assertTrue(empty.achievements.none{it.unlocked})
        val portal=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val mail=run(r,CampaignAdventures.FIRST,"a,inspect,solve",1700000000002L)
        val early=run(r,CampaignAdventures.SECOND,"a",1700000000003L)
        val late=run(r,"missing-star-v1","search",1700000000004L)
        assertEquals(CampaignAdventures.FIRST,HeroJournal.build(r,listOf(portal),emptyList(),today).suggested?.id)
        val active=HeroJournal.build(r,listOf(portal,mail,early,late),emptyList(),today)
        assertEquals(CampaignAdventures.SECOND,active.suggested?.id)
        assertEquals(late,active.resume)
        val complete=run(r,"missing-star-v1","search,collect,offer",1700000000005L)
        val updated=HeroJournal.build(r,listOf(portal,mail,early,complete),emptyList(),today)
        assertEquals(early,updated.resume)
        assertEquals(2,updated.progress.level)
    }

    @Test fun archiveAndBackupRebuildSameProfileWithoutSeparateSavedProgress(){
        val r=hero()
        val p=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val mail=run(r,CampaignAdventures.FIRST,"a,inspect,use-a,keep")
        val draft=BookDraft(r.id).withChapters(r,listOf(p,mail),listOf(mail.id)).asNewEdition()
        val payload=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000002L,
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(p,mail),bookDrafts=listOf(draft))
        val before=HeroJournal.build(r,payload.adventures,payload.bookDrafts,today)
        val restored=BackupCodec.decode(BackupCodec.encode(payload,catalog).toByteArray(),catalog)
        assertEquals(before,HeroJournal.build(restored.results.single().toRow(),restored.adventures.reversed(),restored.bookDrafts,today))
    }
}
