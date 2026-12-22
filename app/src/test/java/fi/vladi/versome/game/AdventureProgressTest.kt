package fi.vladi.versome.game

import fi.vladi.versome.data.*
import fi.vladi.versome.quest.*
import java.io.File
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AdventureProgressTest {
    private val catalog by lazy {
        val path=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),path.readText())
    }
    private fun result():ResultRow {
        val world=catalog.universes.first()
        return ResultRow(UUID.randomUUID().toString(),world.id,world.characters.first().id,
            "10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun run(r:ResultRow,episode:Int,path:String,time:Long=1700000000000L):QuestRun =
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,QuestSeries.episodeIds[episode],path,time)

    @Test fun allFortyPathsAwardExactlyOneOfFifteenUniqueEndingTrophies() {
        val all=mutableSetOf<StoryReward>()
        var count=0
        for(quest in QuestEngine.quests) {
            val rewards=mutableSetOf<StoryReward>()
            fun walk(path:String) {
                val n=QuestEngine.trace(quest,path).last().node
                val reward=AdventureProgress.reward(quest,path)
                if(n.choices.isEmpty()) {
                    assertNotNull(reward)
                    rewards+=checkNotNull(reward); count++
                } else {
                    assertNull(reward)
                    n.choices.forEach { walk(QuestEngine.advance(quest,path,it.id)) }
                }
            }
            walk("")
            assertEquals(3,rewards.size)
            assertTrue(rewards.none { it in all })
            all+=rewards
        }
        assertEquals(40,count)
        assertEquals(StoryReward.entries.toSet(),all)
        assertEquals(3,all.count{it.companion})
    }

    @Test fun unlockingNeedsFourMainChaptersAndTheRightRewardsOnTheSameResult() {
        val r=result();val other=result()
        val piko=run(r,0,"inspect,decode,repair")
        val party=run(r,0,"inspect,decode,broadcast",1700000000001L)
        val star=run(r,1,"search,collect,offer")
        val ordinaryStar=run(r,1,"search,collect,free")
        val map=run(r,2,"unfold,align,connect")
        val time=run(r,3,"bell,sort,gift")
        val main=listOf(piko,star,map,time)
        assertFalse(AdventureProgress.forResult(r,main.dropLast(1)).secretUnlocked)
        assertFalse(AdventureProgress.forResult(r,listOf(party,star,map,time)).secretUnlocked)
        assertFalse(AdventureProgress.forResult(r,listOf(piko,ordinaryStar,map,time)).secretUnlocked)
        assertFalse(AdventureProgress.forResult(r,listOf(piko,ordinaryStar,map,time,star.copy(resultId=other.id))).secretUnlocked)
        assertFalse(AdventureProgress.forResult(r,listOf(piko,ordinaryStar,map,time,star.copy(path="search,collect"))).secretUnlocked)
        val progress=AdventureProgress.forResult(r,main)
        assertTrue(progress.secretUnlocked)
        assertEquals(2,progress.level)
        assertEquals(4,progress.endingCount)
        assertEquals(listOf(StoryReward.PIKO),progress.companions)
        assertEquals(3,progress.items.size)
        assertTrue(AdventureProgress.canStart(QuestSeries.secretId,progress))
        assertFalse(AdventureProgress.canStart("unknown",progress))
        assertEquals(QuestSeries.secretId,QuestSeries.nextEpisode(r,main)?.id)
        // Latest chapter may show a different ending, but unlocked trophies persist in the archive.
        val replay=main+party+piko.copy(id=UUID.randomUUID().toString())
        assertEquals(5,AdventureProgress.forResult(r,replay).endingCount)
        assertTrue(AdventureProgress.forResult(r,replay).secretUnlocked)
        assertEquals(party,QuestSeries.chapters(r,replay).first())
        val secret=run(r,4,"piko,listen,open")
        assertNull(QuestSeries.nextEpisode(r,replay+secret))
        assertEquals(5,QuestSeries.chapters(r,replay+secret).size)
        // If a supporting run is deleted, existing bonus stories remain readable, while new starts are checked.
        val withoutPiko=(replay+secret).filterNot{it.questId==piko.questId && it.path==piko.path}
        assertFalse(AdventureProgress.forResult(r,withoutPiko).secretUnlocked)
        assertTrue(secret.valid())
        assertTrue(QuestSeries.chapters(r,withoutPiko).contains(secret))
    }

    @Test fun archiveAndBackupRestoreExactlyTheSameTrophies() {
        val r=result()
        val runs=listOf(run(r,0,"inspect,decode,repair"),run(r,1,"search,collect,offer"),
            run(r,2,"unfold,align,connect"),run(r,3,"bell,sort,gift"),run(r,4,"lantern,reflect,write"))
        val before=AdventureProgress.forResult(r,runs)
        assertEquals(StoryReward.BLANK_BOOK,AdventureProgress.reward(QuestSeries.episodes[4],runs.last().path))
        val backup=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000000L,
            results=listOf(BackupResult.fromRow(r)),adventures=runs)
        val restored=BackupCodec.decode(BackupCodec.encode(backup,catalog).toByteArray(),catalog)
        assertEquals(before,AdventureProgress.forResult(restored.results.single().toRow(),restored.adventures.reversed()))
        assertEquals(before.items,AdventureProgress.forResult(r,runs.reversed()).items)
    }
}
