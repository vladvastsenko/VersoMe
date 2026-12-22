package fi.vladi.versome.game

import fi.vladi.versome.data.*
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.quest.*
import java.io.File
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class WorldAdventuresTest {
    private val catalog by lazy {
        val path=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),path.readText())
    }
    private fun result(world:String):ResultRow {
        val u=catalog.universe(world)
        return ResultRow(UUID.randomUUID().toString(),u.id,u.characters.first().id,
            "10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun run(r:ResultRow,quest:String,path:String):QuestRun =
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,quest,path,1700000000000L)

    @Test fun everyWorldHasAnIndependentNormalAdventureAndRewardGatedExtraScene() {
        assertEquals(8,WorldAdventures.quests.size)
        val required=mutableSetOf<StoryReward>()
        for(q in WorldAdventures.quests) {
            val world=checkNotNull(q.worldId)
            val r=result(world)
            val empty=AdventureProgress.forResult(r,emptyList())
            assertEquals(27,empty.possibleEndingCount)
            assertTrue(AdventureProgress.canStart(q.id,empty,world))
            assertFalse(AdventureProgress.canStart(q.id,empty))
            assertFalse(AdventureProgress.canStart(q.id,empty,catalog.universes.first{it.id!=world}.id))
            val trophy=checkNotNull(WorldAdventures.requiredReward(q))
            required+=trophy
            val regular=QuestEngine.advanceWithRewards(q,"a,investigate","solve",empty.rewards)
            assertTrue(QuestEngine.complete(q,regular))
            assertEquals(4,QuestEngine.trace(q,regular).size)
            assertThrows(IllegalArgumentException::class.java){
                QuestEngine.advanceWithRewards(q,"a,investigate","use-reward",empty.rewards)
            }
            val bonus=QuestEngine.advanceWithRewards(q,"a,investigate","use-reward",setOf(trophy))
            assertFalse(QuestEngine.complete(q,bonus))
            assertEquals("artifact",QuestEngine.trace(q,bonus).last().node.id)
            // Choice remains in the archived path even if the source trophy is removed later.
            val done=QuestEngine.advanceWithRewards(q,bonus,"keep",empty.rewards)
            assertEquals(5,QuestEngine.trace(q,done).size)
            assertTrue(QuestEngine.validForWorld(q.id,done,world))
            assertFalse(QuestEngine.validForWorld(q.id,done,catalog.universes.first{it.id!=world}.id))
            assertNotEquals(AdventureProgress.reward(q,regular),AdventureProgress.reward(q,done))
            val progress=AdventureProgress.forResult(r,listOf(run(r,q.id,regular),run(r,q.id,done)))
            assertEquals(2,progress.endingCount)
            assertTrue(WorldAdventures.rewardsForWorld(world).containsAll(progress.rewards))
        }
        assertEquals(8,required.size)
    }

    @Test fun historicalArtifactChoiceSurvivesBackupAndDoesNotContaminateSeries() {
        val r=result("aliens")
        val alien=checkNotNull(WorldAdventures.forWorld("aliens"))
        val source=run(r,"missing-star-v1","search,collect,offer")
        val reward=AdventureProgress.forResult(r,listOf(source))
        val secret=QuestEngine.advanceWithRewards(alien,"b,investigate","use-reward",reward.rewards)
        val finish=run(r,alien.id,QuestEngine.advanceWithRewards(alien,secret,"keep",emptySet()))
        assertEquals(listOf(source),QuestSeries.chapters(r,listOf(finish,source)))
        // Source deleted: past legitimate paths are still readable and exportable.
        val backup=CollectionBackup(catalogVersion=catalog.version,exportedAt=1700000000000L,
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(finish))
        val restored=BackupCodec.decode(BackupCodec.encode(backup,catalog).toByteArray(),catalog)
        assertEquals(listOf(finish),restored.adventures)
        assertEquals(setOf(StoryReward.ALI_ATLAS),AdventureProgress.forResult(r,restored.adventures).rewards)
        val character=checkNotNull(catalog.character(r.characterId))
        val comic=ComicRequest(r.universeId,character,null,alien,finish.path,"ru")
        assertEquals(listOf(comic),ComicBookRequest(listOf(comic),false).chapters)
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(comic),true)}
        assertThrows(IllegalArgumentException::class.java){comic.copy(worldId="robots")}
        // Wrong world in an otherwise structurally valid saved path is rejected.
        val wrong=run(r,checkNotNull(WorldAdventures.forWorld("robots")).id,"a,investigate,solve")
        assertTrue(wrong.valid())
        assertFalse(wrong.belongsTo(r))
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(backup.copy(adventures=listOf(wrong)),catalog)}
        assertEquals(0,AdventureProgress.forResult(r,listOf(wrong)).endingCount)
    }
}
