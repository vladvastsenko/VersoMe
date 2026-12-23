package fi.vladi.versome.quest

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow

enum class MapDiscovery { HOME, VISITED, REACHABLE, LOCKED }
data class WorldLink private constructor(val from:String,val to:String) {
    companion object {
        fun between(a:String,b:String):WorldLink? = if(a==b)null else if(a<b)WorldLink(a,b) else WorldLink(b,a)
    }
}
data class MapRoute(
    val quest:QuestDefinition,
    val settings:Set<String>,
    val reachable:Set<String>,
    val visited:Set<String>,
    val canStart:Boolean,
    val resume:QuestRun?,
    val completed:QuestRun?
)
data class MultiverseMap(
    val home:String,
    val worlds:List<String>,
    val visited:Set<String>,
    val reachable:Set<String>,
    val visitedLinks:Set<WorldLink>,
    val openLinks:Set<WorldLink>,
    val routes:List<MapRoute>,
    val progress:StoryProgress
) {
    val discoveredWorlds get() = worlds.filter{worldStatus(it) in setOf(MapDiscovery.HOME,MapDiscovery.VISITED)}
    val locationIds get() = worlds.flatMap{listOf(QuestEngine.setting(it,false),QuestEngine.setting(it,true))}.distinct()
    fun worldStatus(world:String):MapDiscovery = when {
        world==home -> MapDiscovery.HOME
        visited.any{worldOf(it,worlds)==world} -> MapDiscovery.VISITED
        reachable.any{worldOf(it,worlds)==world} -> MapDiscovery.REACHABLE
        else -> MapDiscovery.LOCKED
    }
    fun locationStatus(setting:String):MapDiscovery = when(setting){
        in visited -> MapDiscovery.VISITED
        in reachable -> MapDiscovery.REACHABLE
        else -> MapDiscovery.LOCKED
    }
    fun routesFor(world:String) = routes.filter{route->route.settings.any{worldOf(it,worlds)==world}}

    companion object {
        fun worldOf(setting:String,worlds:List<String>):String? =
            worlds.firstOrNull{setting==QuestEngine.setting(it,false)||setting==QuestEngine.setting(it,true)}

        /** A map is a read-only projection of an exact hero's durable paths. A gated
         * branch is not a visited location until the player actually reaches it. */
        fun build(result:ResultRow,runs:List<QuestRun>,worldIds:List<String>):MultiverseMap {
            val worlds=worldIds.distinct()
            val owned=runs.filter{it.belongsTo(result)}.distinctBy{it.id}
            val progress=AdventureProgress.forResult(result,owned)
            val actual=linkedSetOf<String>()
            val accessible=linkedSetOf<String>()
            val visitedLinks=linkedSetOf<WorldLink>()
            val openLinks=linkedSetOf<WorldLink>()
            fun link(a:String,b:String):WorldLink? {
                val first=worldOf(a,worlds)?:return null
                val second=worldOf(b,worlds)?:return null
                return WorldLink.between(first,second)
            }
            val routes=QuestEngine.quests.filter{it.supportsWorld(result.universeId)}.map { quest ->
                fun setting(node:QuestNode)=QuestEngine.sceneSetting(result.universeId,node)
                val possible=quest.nodes.map(::setting).toSet()
                val visited=linkedSetOf<String>()
                val reachable=linkedSetOf<String>()
                val runsForQuest=owned.filter{it.questId==quest.id}
                val complete=runsForQuest.filter{QuestEngine.complete(quest,it.path)}
                val unfinished=runsForQuest.filterNot{QuestEngine.complete(quest,it.path)}
                val newest=compareBy<QuestRun>{it.createdAt}.thenBy{it.id}
                for(run in runsForQuest){
                    val trace=QuestEngine.trace(quest,run.path).map{setting(it.node)}
                    visited+=trace
                    trace.zipWithNext().mapNotNull{(a,b)->link(a,b)}.forEach{visitedLinks+=it}
                }
                val start=AdventureProgress.canStart(quest.id,progress,result.universeId)
                val seen=hashSetOf<String>()
                fun walk(node:QuestNode){
                    if(!seen.add(node.id))return
                    val from=setting(node)
                    reachable+=from
                    for(choice in node.choices.filter{QuestEngine.available(it,progress.rewards)}){
                        val next=quest.node(choice.next)
                        link(from,setting(next))?.let{openLinks+=it}
                        walk(next)
                    }
                }
                if(start)walk(quest.node("start"))
                // Even if an older prerequisite was deleted, an unfinished saved path
                // remains resumable and its remaining choices obey the current reward gates.
                unfinished.forEach{walk(QuestEngine.trace(quest,it.path).last().node)}
                actual+=visited
                accessible+=reachable
                MapRoute(quest,possible,reachable,visited,start,unfinished.maxWithOrNull(newest),complete.maxWithOrNull(newest))
            }
            return MultiverseMap(result.universeId,worlds,actual,accessible,visitedLinks,openLinks,routes,progress)
        }
    }
}
