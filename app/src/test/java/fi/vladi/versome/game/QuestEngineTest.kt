package fi.vladi.versome.game

import fi.vladi.versome.quest.*
import fi.vladi.versome.data.QuestRun
import java.io.File
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json

class QuestEngineTest {
    @Test fun everyBranchTerminatesAndAllEndingsAreReachable() {
        for(quest in QuestEngine.quests) {
            assertEquals(quest.nodes.size,quest.nodes.map { it.id }.distinct().size)
            val endings=mutableSetOf<String>()
            val paths=mutableSetOf<String>()
            val visited=mutableSetOf<String>()
            fun walk(path:String) {
                val trace=QuestEngine.trace(quest,path)
                val node=trace.last().node
                visited+=node.id
                if(node.choices.isEmpty()) {
                    assertTrue(trace.size in 4..quest.maxDecisions+1)
                    assertTrue(trace.dropLast(1).all { it.action!=null })
                    assertNull(trace.last().action)
                    assertTrue(QuestEngine.complete(quest,path))
                    endings+=node.id; paths+=path
                } else {
                    assertTrue(trace.size<quest.maxDecisions+1)
                    assertFalse(QuestEngine.complete(quest,path))
                    assertEquals(node.choices.size,node.choices.map{it.id}.distinct().size)
                    for(choice in node.choices)walk(QuestEngine.advance(quest,path,choice.id))
                }
            }
            walk("")
            assertEquals(if(CampaignAdventures.contains(quest.id))16 else if(quest.worldId==null)8 else 12,paths.size)
            assertEquals(3,endings.size)
            assertEquals(quest.nodes.map{it.id}.toSet(),visited)
        }
    }

    @Test fun invalidAndRepeatedChoicesRejected() {
        for(quest in QuestEngine.quests) {
            assertFalse(QuestEngine.valid(quest.id,"invalid"))
            val first=quest.node("start").choices.first().id
            assertFalse(QuestEngine.valid(quest.id,"$first,$first"))
            assertFalse(QuestEngine.valid(quest.id,",$first"))
            var path=""
            while(!QuestEngine.complete(quest,path))
                path=QuestEngine.advance(quest,path,QuestEngine.trace(quest,path).last().node.choices.first().id)
            assertThrows(IllegalArgumentException::class.java){QuestEngine.advance(quest,path,"again")}
        }
        assertFalse(QuestEngine.valid("missing",""))
    }

    @Test fun savedDecisionPathRoundTripsWithoutAppearanceData() {
        val quest=QuestEngine.quests.first()
        val path=QuestEngine.advance(quest,"",quest.node("start").choices.first().id)
        val run=QuestRun(UUID.randomUUID().toString(),UUID.randomUUID().toString(),"hero-patch",quest.id,path,1700000000000L)
        val json=Json.encodeToString(QuestRun.serializer(),run)
        val decoded=Json.decodeFromString(QuestRun.serializer(),json)
        assertEquals(run,decoded)
        assertTrue(decoded.valid())
        assertFalse(json.contains("appearance",ignoreCase=true))
        assertEquals(QuestEngine.trace(quest,run.path),QuestEngine.trace(quest,decoded.path))
    }

    @Test fun everyWorldHasBothExistingSceneAssets() {
        val assets=listOf(File("src/main/assets"),File("app/src/main/assets")).first{File(it,"catalog.json").isFile}
        val catalog=Json.decodeFromString(Catalog.serializer(),File(assets,"catalog.json").readText())
        assertEquals(catalog.universes.map{it.id}.toSet(),WorldAdventures.quests.map{it.worldId}.toSet())
        for(u in catalog.universes) for(alternate in listOf(false,true)) {
            assertTrue(File(assets,"worlds/${QuestEngine.setting(u.id,alternate)}.webp").isFile)
        }
    }
}
