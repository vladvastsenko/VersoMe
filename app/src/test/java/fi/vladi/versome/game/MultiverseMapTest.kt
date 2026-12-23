package fi.vladi.versome.game

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.quest.*
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID
import java.io.File
import kotlinx.serialization.json.Json

class MultiverseMapTest {
    private val catalog by lazy{
        val file=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first{it.isFile}
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    private val worlds get()=catalog.universes.map{it.id}
    private fun hero(world:String="aliens"):ResultRow{
        val u=catalog.universe(world)
        return ResultRow(UUID.randomUUID().toString(),u.id,u.characters.first().id,
            "10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun run(r:ResultRow,quest:String,path:String,time:Long=1700000000001L)=
        QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,quest,path,time)
    private fun map(r:ResultRow,vararg runs:QuestRun)=MultiverseMap.build(r,runs.toList(),worlds)

    @Test fun initialMapUsesExactHeroAndShowsAllWorldsButNotUnvisitedLocations(){
        val r=hero();val other=hero()
        val p=run(other,"misaddressed-portal-v1","inspect,decode,repair")
        val invalid=run(r,"misaddressed-portal-v1","not-a-choice")
        val m=map(r,p,invalid)
        assertEquals(8,m.worlds.size)
        assertEquals(16,m.locationIds.size)
        assertEquals(listOf("aliens"),m.discoveredWorlds)
        assertEquals(emptySet<String>(),m.visited)
        assertEquals(MapDiscovery.HOME,m.worldStatus("aliens"))
        assertEquals(MapDiscovery.LOCKED,m.worldStatus("travelers"))
        assertEquals(MapDiscovery.REACHABLE,m.locationStatus("aliens-canyon"))
        assertTrue(m.visitedLinks.isEmpty())
        assertTrue(m.openLinks.isEmpty())
        assertTrue(m.routesFor("villains").isEmpty())
    }

    @Test fun secretBranchNeedsActualRewardAndRouteIsNotVisitedUntilTravelled(){
        val r=hero()
        val party=run(r,"misaddressed-portal-v1","inspect,decode,broadcast")
        val piko=run(r,"misaddressed-portal-v1","inspect,decode,repair")
        val initial=map(r,party)
        assertEquals(MapDiscovery.REACHABLE,initial.worldStatus("travelers"))
        assertEquals(MapDiscovery.LOCKED,initial.locationStatus("wizards-library"))
        assertTrue(initial.routesFor("wizards").any{it.quest.id==CampaignAdventures.FIRST})
        val open=map(r,piko)
        assertEquals(MapDiscovery.REACHABLE,open.locationStatus("wizards-library"))
        assertFalse("wizards-library" in open.visited)
        val trip=run(r,CampaignAdventures.FIRST,"a,inspect")
        val active=map(r,piko,trip)
        val edge=checkNotNull(WorldLink.between("travelers","robots"))
        assertTrue(edge in active.visitedLinks)
        assertTrue(edge in active.openLinks)
        assertEquals(MapDiscovery.VISITED,active.worldStatus("robots"))
        assertEquals(MapDiscovery.REACHABLE,active.worldStatus("wizards"))
        assertEquals(trip,active.routes.single{it.quest.id==CampaignAdventures.FIRST}.resume)
        val secret=trip.copy(path="a,inspect,use-a,keep")
        val finished=map(r,piko,secret)
        assertEquals(MapDiscovery.VISITED,finished.locationStatus("wizards-library"))
        assertEquals(secret,finished.routes.single{it.quest.id==CampaignAdventures.FIRST}.completed)
        assertTrue(finished.routes.single{it.quest.id==CampaignAdventures.SECOND}.canStart)
    }

    @Test fun removingPrerequisitesDoesNotInvalidateArchivedJourneysOrResume(){
        val r=hero()
        val saved=run(r,CampaignAdventures.FIRST,"a,inspect,use-a,keep")
        val draft=run(r,CampaignAdventures.FIRST,"a,inspect,use-a",1700000000002L)
        val m=map(r,saved,draft)
        val route=m.routes.single{it.quest.id==CampaignAdventures.FIRST}
        assertFalse(route.canStart)
        assertEquals(saved,route.completed)
        assertEquals(draft,route.resume)
        assertTrue("wizards-library" in route.visited)
        assertTrue("wizards-library" in route.reachable)
        assertTrue(checkNotNull(WorldLink.between("robots","wizards")) in m.visitedLinks)
        assertEquals(MapDiscovery.VISITED,m.worldStatus("wizards"))
        assertEquals(m,map(r,draft,saved))
    }

    @Test fun everyPossibleLocationReferencesBundledArtAndEveryHomeHasAQuest(){
        val assetRoot=listOf(File("src/main/assets"),File("app/src/main/assets")).first{it.isDirectory}
        worlds.forEach{world->
            val m=map(hero(world))
            assertTrue(m.routesFor(world).any{it.quest.worldId==world && it.canStart})
            for(route in m.routes)for(location in route.settings){
                assertNotNull(MultiverseMap.worldOf(location,worlds))
                assertTrue(File(assetRoot,"worlds/$location.webp").isFile)
            }
        }
        assertNull(WorldLink.between("robots","robots"))
        assertEquals(WorldLink.between("robots","aliens"),WorldLink.between("aliens","robots"))
    }
}
