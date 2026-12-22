package fi.vladi.versome.game

import fi.vladi.versome.avatar.Appearance
import fi.vladi.versome.avatar.AvatarScenes
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.quest.*
import java.io.File
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class QuestSeriesTest {
    private val catalog by lazy {
        val path=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),path.readText())
    }
    private val world get()=catalog.universes.first()
    private val character get()=world.characters.first()
    private fun result()=ResultRow(UUID.randomUUID().toString(),world.id,character.id,"10,20,30,40,50,60",1700000000000L,catalog.version)
    private fun path(quest:QuestDefinition):String {
        var path=""
        while(!QuestEngine.complete(quest,path)){
            val choice=QuestEngine.trace(quest,path).last().node.choices.first()
            path=QuestEngine.advance(quest,path,choice.id)
        }
        return path
    }
    private fun run(result:ResultRow,episode:Int,finished:Boolean,time:Long):QuestRun {
        val quest=QuestSeries.episodes[episode]
        return QuestRun(UUID.randomUUID().toString(),result.id,result.characterId,quest.id,
            if(finished)path(quest) else "",time)
    }

    @Test fun volumeContainsOnlyOwnedCompletedEpisodesInOrder() {
        val r=result();val other=result()
        val p1=run(r,0,true,1700000000000L)
        val p3=run(r,2,true,1700000000001L)
        val unfinished=run(r,1,false,1700000000002L)
        val replay=run(r,0,true,1700000000003L)
        val newerDraft=run(r,0,false,1700000000004L)
        val foreign=run(other,1,true,1700000000005L)
        val all=listOf(foreign,unfinished,p3,p1,newerDraft,replay)
        assertEquals(listOf(replay,p3),QuestSeries.chapters(r,all))
        assertEquals(QuestSeries.episodes[1],QuestSeries.nextEpisode(r,all))
        assertEquals(unfinished,QuestSeries.unfinished(r,all,unfinished.questId))
        val finish=run(r,1,true,1700000000006L)
        assertEquals(listOf(replay,finish,p3),QuestSeries.chapters(r,all+finish))
        assertEquals(QuestSeries.episodes[3],QuestSeries.nextEpisode(r,all+finish))
        val fourth=run(r,3,true,1700000000007L)
        assertNull(QuestSeries.nextEpisode(r,all+finish+fourth))
    }
    @Test fun bookRequiresCompletedPathsAndConsistentCharacterAppearance() {
        val first=QuestSeries.episodes[0];val second=QuestSeries.episodes[1]
        val a=ComicRequest(world.id,character,null,first,path(first),"ru")
        val b=ComicRequest(world.id,character,null,second,path(second),"ru")
        assertEquals(listOf(a,b),ComicBookRequest(listOf(a,b),true).chapters)
        assertEquals(listOf(a),ComicBookRequest(listOf(a),false).chapters)
        val full=QuestSeries.episodes.map { ComicRequest(world.id,character,null,it,path(it),"ru") }
        assertEquals(5,ComicBookRequest(full,true).chapters.size)
        assertEquals(listOf(full.last()),ComicBookRequest(listOf(full.last()),false).chapters)
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(a.copy(path="")),true)}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(b,a),true)}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(a,a),true)}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(a,b),false)}
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(a,b.copy(character=world.characters[1])),true)}
        val avatar=AvatarScenes.create(world.id,character.id,Appearance())
        assertThrows(IllegalArgumentException::class.java){ComicBookRequest(listOf(a,b.copy(avatar=avatar)),true)}
    }
}
