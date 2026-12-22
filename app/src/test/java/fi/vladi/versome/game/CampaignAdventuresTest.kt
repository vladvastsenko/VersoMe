package fi.vladi.versome.game

import fi.vladi.versome.data.*
import fi.vladi.versome.quest.*
import fi.vladi.versome.export.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class CampaignAdventuresTest {
    private val assets=listOf(File("src/main/assets"),File("app/src/main/assets")).first{File(it,"catalog.json").isFile}
    private val catalog by lazy{Json.decodeFromString(Catalog.serializer(),File(assets,"catalog.json").readText())}
    private fun hero():ResultRow {
        val w=catalog.universes.first()
        return ResultRow(UUID.randomUUID().toString(),w.id,w.characters.first().id,"10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun run(r:ResultRow,id:String,path:String,time:Long=1700000000001L)=
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,id,path,time)
    private fun progress(r:ResultRow,vararg runs:QuestRun)=AdventureProgress.forResult(r,runs.toList())
    @Test fun previousResultsUnlockCampaignOnlyForSameSavedHero() {
        val r=hero();val other=hero()
        val portal=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val mail=run(r,CampaignAdventures.FIRST,"a,inspect,solve")
        val monday=run(r,CampaignAdventures.SECOND,"b,ask,solve")
        assertFalse(CampaignAdventures.canStart(CampaignAdventures.FIRST,progress(r)))
        assertFalse(CampaignAdventures.canStart(CampaignAdventures.FIRST,progress(other,portal)))
        assertTrue(AdventureProgress.canStart(CampaignAdventures.FIRST,progress(r,portal)))
        assertFalse(CampaignAdventures.canStart(CampaignAdventures.SECOND,progress(r,portal)))
        assertTrue(AdventureProgress.canStart(CampaignAdventures.SECOND,progress(r,portal,mail)))
        assertFalse(AdventureProgress.canStart(CampaignAdventures.THIRD,progress(r,portal,mail)))
        assertTrue(AdventureProgress.canStart(CampaignAdventures.THIRD,progress(r,portal,mail,monday)))
        assertFalse(CampaignAdventures.canStart(CampaignAdventures.SECOND,progress(r,portal,mail.copy(path="a,inspect"))))
    }

    @Test fun differentEndingsGiveDifferentOptionalActionsAndAllNormalRoutesRemainOpen() {
        val r=hero()
        val piko=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val cafe=run(r,"misaddressed-portal-v1","inspect,ask,unpack")
        val q=CampaignAdventures.quests.first()
        assertTrue(QuestEngine.complete(q,QuestEngine.advanceWithRewards(q,"a,inspect","solve",emptySet())))
        assertThrows(IllegalArgumentException::class.java){QuestEngine.advanceWithRewards(q,"a,inspect","use-a",progress(r,cafe).rewards)}
        assertThrows(IllegalArgumentException::class.java){QuestEngine.advanceWithRewards(q,"b,ask","use-b",progress(r,piko).rewards)}
        val secretA=QuestEngine.advanceWithRewards(q,"a,inspect","use-a",progress(r,piko).rewards)
        val secretB=QuestEngine.advanceWithRewards(q,"b,ask","use-b",progress(r,cafe).rewards)
        assertEquals("bonus-a",QuestEngine.trace(q,secretA).last().node.id)
        assertEquals("bonus-b",QuestEngine.trace(q,secretB).last().node.id)
        // Archived decisions do not become invalid after a supporting trophy is removed.
        val folded=run(r,q.id,QuestEngine.advanceWithRewards(q,secretB,"keep",emptySet()))
        val stamp=run(r,q.id,"a,inspect,solve")
        val next=CampaignAdventures.quests[1]
        assertEquals(setOf(StoryReward.FOLDED_ROUTE),progress(r,folded).rewards)
        assertEquals(setOf(StoryReward.RETURN_STAMP),progress(r,stamp).rewards)
        assertThrows(IllegalArgumentException::class.java){QuestEngine.advanceWithRewards(next,"a,inspect","use-a",progress(r,folded).rewards)}
        assertThrows(IllegalArgumentException::class.java){QuestEngine.advanceWithRewards(next,"b,ask","use-b",progress(r,stamp).rewards)}
        assertEquals("bonus-a",QuestEngine.trace(next,QuestEngine.advanceWithRewards(next,"a,inspect","use-a",progress(r,stamp).rewards)).last().node.id)
        val extra=run(r,next.id,QuestEngine.advanceWithRewards(next,
            QuestEngine.advanceWithRewards(next,"b,ask","use-b",progress(r,folded).rewards),"keep",emptySet()))
        val final=CampaignAdventures.quests[2]
        assertThrows(IllegalArgumentException::class.java){QuestEngine.advanceWithRewards(final,"a,inspect","use-a",progress(r,extra).rewards)}
        assertEquals("bonus-b",QuestEngine.trace(final,QuestEngine.advanceWithRewards(final,"b,ask","use-b",progress(r,extra).rewards)).last().node.id)
    }

    @Test fun campaignBookUsesOnlyLatestOwnedCompletedChaptersInNarrativeOrderAndBacksUp() {
        val r=hero();val other=hero()
        val a=run(r,CampaignAdventures.FIRST,"a,inspect,solve")
        val latest=run(r,CampaignAdventures.FIRST,"b,ask,share",1700000000002L)
        val b=run(r,CampaignAdventures.SECOND,"a,inspect,solve")
        val c=run(r,CampaignAdventures.THIRD,"b,ask,solve")
        val foreign=run(other,CampaignAdventures.FIRST,"a,inspect,solve",1700000000003L)
        val partial=run(r,CampaignAdventures.SECOND,"a,inspect",1700000000003L)
        val all=listOf(c,a,latest,b,foreign,partial)
        val draft=BookDraft.campaignInitial(r,all,"The Tomorrow Files").asNewEdition()
        assertEquals(listOf(latest,b,c),draft.selectedRuns(r,all))
        assertTrue(QuestSeries.chapters(r,all).isEmpty())
        val today=java.time.LocalDate.of(2026,12,22)
        assertTrue(MissionCalendar.summary(today,listOf(r,other),all).adventureBadges.single{it.id=="story_tomorrow_files"}.unlocked)
        assertFalse(MissionCalendar.summary(today,listOf(r,other),listOf(latest,b,c.copy(resultId=other.id))).adventureBadges.single{it.id=="story_tomorrow_files"}.unlocked)
        val backup=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000003L,
            results=listOf(BackupResult.fromRow(r),BackupResult.fromRow(other)),adventures=all,bookDrafts=listOf(draft))
        assertEquals(backup,BackupCodec.decode(BackupCodec.encode(backup,catalog).toByteArray(),catalog))
        val character=checkNotNull(catalog.character(r.characterId))
        val chapters=draft.selectedRuns(r,all).map{ComicRequest(r.universeId,character,null,checkNotNull(QuestEngine.definition(it.questId)),it.path,"ru")}
        assertEquals(3,ComicBookRequest(chapters,false,ComicBookEdition(draft.title,BookCoverTheme.MIDNIGHT,0,0)).chapters.size)
    }

    @Test fun eachNewLocationIsAlreadyBundledAndWorksForAllHeroes() {
        val locations=CampaignAdventures.quests.flatMap{it.nodes}.map{checkNotNull(it.sceneSetting)}.toSet()
        assertTrue(locations.size>=6)
        for(quest in CampaignAdventures.quests)for(world in catalog.universes){
            assertTrue(quest.supportsWorld(world.id))
            for(node in quest.nodes)assertTrue(File(assets,"worlds/${QuestEngine.sceneSetting(world.id,node)}.webp").isFile)
        }
    }
}
