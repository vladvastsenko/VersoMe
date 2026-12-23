package fi.vladi.versome.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private fun statusKey(status:MapDiscovery)=when(status){
    MapDiscovery.HOME->TextKey.MAP_HOME
    MapDiscovery.VISITED->TextKey.MAP_VISITED
    MapDiscovery.REACHABLE->TextKey.MAP_REACHABLE
    MapDiscovery.LOCKED->TextKey.MAP_LOCKED
}
private fun locationKey(world:String)=when(world){
    "aliens"->TextKey.MAP_LOCATION_ALIENS
    "robots"->TextKey.MAP_LOCATION_ROBOTS
    "wizards"->TextKey.MAP_LOCATION_WIZARDS
    "heroes"->TextKey.MAP_LOCATION_HEROES
    "villains"->TextKey.MAP_LOCATION_VILLAINS
    "mythics"->TextKey.MAP_LOCATION_MYTHICS
    "fantasy"->TextKey.MAP_LOCATION_FANTASY
    "travelers"->TextKey.MAP_LOCATION_TRAVELERS
    else->TextKey.MAP_HIDDEN_LOCATION
}
private fun statusMark(status:MapDiscovery)=when(status){
    MapDiscovery.HOME->"⌂"
    MapDiscovery.VISITED->"✓"
    MapDiscovery.REACHABLE->"○"
    MapDiscovery.LOCKED->"🔒"
}

@Composable
internal fun MultiverseScreen(catalog:Catalog,results:List<ResultRow>,runs:List<QuestRun>,heroId:String?,
                               lang:String,busy:Boolean,selectHero:(String)->Unit,
                               start:(String,String)->Unit,resume:(String)->Unit,discover:()->Unit){
    Text(tr(lang,TextKey.MULTIVERSE_MAP),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(tr(lang,TextKey.MAP_SUBTITLE),style=MaterialTheme.typography.bodyMedium)
    val heroes=remember(catalog,results){results.filter{catalog.character(it.characterId)!=null}}
    val hero=heroes.firstOrNull{it.id==heroId}?:heroes.firstOrNull()
    if(hero==null){
        Text(tr(lang,TextKey.QUEST_NO_HERO))
        Button(onClick=discover,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.CHOOSE_A_UNIVERSE))}
        return
    }
    val character=checkNotNull(catalog.character(hero.characterId))
    var menu by remember{mutableStateOf(false)}
    val date=remember(lang){DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.forLanguageTag(lang))}
    Box(Modifier.fillMaxWidth()){
        OutlinedButton(onClick={menu=true},enabled=!busy,modifier=Modifier.fillMaxWidth()){
            Portrait(character,Modifier.size(42.dp).clip(CircleShape),hero.avatarScene(),192)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)){
                Text(character.name,fontWeight=FontWeight.Bold)
                Text(date.format(Date(hero.createdAt)),style=MaterialTheme.typography.labelSmall)
            }
            Text("▾")
        }
        DropdownMenu(expanded=menu,onDismissRequest={menu=false},modifier=Modifier.heightIn(max=360.dp)){
            heroes.forEach{row->
                DropdownMenuItem(text={
                    Column{
                        Text(checkNotNull(catalog.character(row.characterId)).name)
                        Text(catalog.universe(row.universeId).title.inLanguage(lang)+" · "+date.format(Date(row.createdAt)),style=MaterialTheme.typography.bodySmall)
                    }
                },onClick={menu=false;selectHero(row.id)})
            }
        }
    }
    val map=remember(hero,runs,catalog){MultiverseMap.build(hero,runs,catalog.universes.map{it.id})}
    var selected by rememberSaveable(hero.id){mutableStateOf(hero.universeId)}
    val world=selected.takeIf{it in map.worlds}?:hero.universeId
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)){
        Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr(lang,TextKey.MAP_WORLDS,map.discoveredWorlds.size,map.worlds.size),fontWeight=FontWeight.Bold)
            LinearProgressIndicator(progress={map.discoveredWorlds.size.toFloat()/map.worlds.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())
            Text(tr(lang,TextKey.MAP_LOCATIONS,map.visited.count{it in map.locationIds},map.locationIds.size),style=MaterialTheme.typography.bodySmall)
            WorldGraph(map,catalog,hero,character,world,lang,busy){selected=it}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                MapLegend(true,tr(lang,TextKey.MAP_VISITED_LINK),Modifier.weight(1f))
                MapLegend(false,tr(lang,TextKey.MAP_OPEN_LINK),Modifier.weight(1f))
            }
            Text(tr(lang,TextKey.MAP_TAP_WORLD),style=MaterialTheme.typography.bodySmall)
        }
    }
    val universe=catalog.universe(world)
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(universe.title.inLanguage(lang),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(statusMark(map.worldStatus(world))+" "+tr(lang,statusKey(map.worldStatus(world))),color=MaterialTheme.colorScheme.primary)
            for(alt in listOf(false,true)){
                val setting=QuestEngine.setting(world,alt)
                val status=map.locationStatus(setting)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    if(status!=MapDiscovery.LOCKED || (!alt && world==hero.universeId))
                        SettingArt(setting,Modifier.size(84.dp,60.dp).clip(RoundedCornerShape(10.dp)))
                    else Box(Modifier.size(84.dp,60.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
                        Text("🔒",fontSize=24.sp)
                    }
                    Column(Modifier.weight(1f)){
                        Text(tr(lang,if(status==MapDiscovery.LOCKED && alt)TextKey.MAP_HIDDEN_LOCATION else if(alt)locationKey(world) else TextKey.MAP_MAIN_LOCATION),fontWeight=FontWeight.Medium)
                        Text(tr(lang,statusKey(status)),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    Text(tr(lang,TextKey.MAP_ROUTES),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    val routes=map.routesFor(world).sortedWith(compareByDescending<MapRoute>{it.resume!=null}.thenByDescending{it.canStart}.thenByDescending{it.completed!=null})
    if(routes.isEmpty())Text(tr(lang,TextKey.MAP_NO_ROUTES),style=MaterialTheme.typography.bodyMedium)
    routes.forEach{route->
        key(route.quest.id){
            RouteCard(route,map,world,hero,lang,busy,start,resume)
        }
    }
}

@Composable
private fun WorldGraph(map:MultiverseMap,catalog:Catalog,hero:ResultRow,character:Character,selected:String,lang:String,busy:Boolean,onSelect:(String)->Unit){
    val ring=remember(map.worlds){
        map.worlds.mapIndexed{index,id->
            val angle=-Math.PI/2+index*2*Math.PI/map.worlds.size
            id to Offset((.5+.365*cos(angle)).toFloat(),(.5+.365*sin(angle)).toFloat())
        }.toMap()
    }
    val visitedColor=MaterialTheme.colorScheme.primary
    val openColor=MaterialTheme.colorScheme.secondary.copy(alpha=.65f)
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        BoxWithConstraints(Modifier.widthIn(max=440.dp).fillMaxWidth().aspectRatio(1f)){
            val diameter=(maxWidth*.25f).coerceIn(48.dp,84.dp)
            val extent=maxWidth
            Canvas(Modifier.fillMaxSize()){
                fun point(id:String)=ring[id]?.let{Offset(it.x*size.width,it.y*size.height)}
                val dashed=PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),4.dp.toPx()))
                for(link in map.openLinks-map.visitedLinks){
                    val a=point(link.from)?:continue;val b=point(link.to)?:continue
                    drawLine(openColor,a,b,strokeWidth=1.6.dp.toPx(),pathEffect=dashed)
                }
                for(link in map.visitedLinks){
                    val a=point(link.from)?:continue;val b=point(link.to)?:continue
                    drawLine(visitedColor,a,b,strokeWidth=3.dp.toPx())
                }
            }
            val heroSize=(extent*.19f).coerceIn(48.dp,72.dp)
            Portrait(character,Modifier.align(Alignment.Center).size(heroSize).clip(CircleShape).border(2.dp,visitedColor,CircleShape),hero.avatarScene(),192)
            for((id,point) in ring){
                val u=catalog.universe(id)
                val status=map.worldStatus(id)
                val color=when(status){
                    MapDiscovery.HOME,MapDiscovery.VISITED->visitedColor
                    MapDiscovery.REACHABLE->openColor
                    MapDiscovery.LOCKED->MaterialTheme.colorScheme.outlineVariant
                }
                val desc=u.title.inLanguage(lang)+", "+tr(lang,statusKey(status))
                val shape=RoundedCornerShape(12.dp)
                Column(Modifier.offset(extent*point.x-diameter/2,extent*point.y-diameter/2)
                    .size(diameter).clip(shape).background(MaterialTheme.colorScheme.surface)
                    .border(if(selected==id)3.dp else 1.dp,color,shape)
                    .clickable(enabled=!busy,role=Role.Button){onSelect(id)}
                    .semantics{contentDescription=desc}.padding(3.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(2.dp)){
                        Text(u.symbol,fontSize=18.sp,maxLines=1)
                        Text(statusMark(status),fontSize=12.sp,color=color)
                    }
                    Text(u.title.inLanguage(lang),fontSize=10.sp,lineHeight=11.sp,maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun MapLegend(visited:Boolean,label:String,modifier:Modifier){
    val color=if(visited)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
        Canvas(Modifier.width(22.dp).height(10.dp)){
            drawLine(color,Offset(0f,size.height/2),Offset(size.width,size.height/2),strokeWidth=2.dp.toPx(),
                pathEffect=if(visited)null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),3.dp.toPx())))
        }
        Text(label,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RouteCard(route:MapRoute,map:MultiverseMap,world:String,hero:ResultRow,lang:String,busy:Boolean,
                      start:(String,String)->Unit,resume:(String)->Unit){
    val q=route.quest
    val worldReachable=route.reachable.any{MultiverseMap.worldOf(it,map.worlds)==world}
    val worldVisited=route.visited.any{MultiverseMap.worldOf(it,map.worlds)==world}
    val status=when{
        worldVisited->MapDiscovery.VISITED
        worldReachable->MapDiscovery.REACHABLE
        else->MapDiscovery.LOCKED
    }
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(statusMark(status)+" "+tr(lang,statusKey(status)),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelMedium)
            val hidden=q.id==QuestSeries.secretId && !route.canStart && route.resume==null && route.completed==null
            Text(tr(lang,if(hidden)TextKey.STORY_SECRET else q.title),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
            if(!hidden)Text(tr(lang,q.intro),style=MaterialTheme.typography.bodySmall)
            if(!route.canStart){
                val prerequisite=CampaignAdventures.prerequisite(q.id)?.let(QuestEngine::definition)
                if(prerequisite!=null)Text(tr(lang,TextKey.CAMPAIGN_LOCKED,tr(lang,prerequisite.title)),style=MaterialTheme.typography.bodySmall)
                else if(q.id==QuestSeries.secretId)Text(tr(lang,TextKey.STORY_SECRET_HINT),style=MaterialTheme.typography.bodySmall)
            }else if(!worldReachable)Text(tr(lang,TextKey.MAP_LOCATION_GATE),style=MaterialTheme.typography.bodySmall)
            route.resume?.let{run->
                Button(onClick={resume(run.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.SERIES_RESUME))}
            }
            if(route.canStart){
                OutlinedButton(onClick={start(hero.id,q.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                    Text(tr(lang,if(route.completed!=null)TextKey.SERIES_REPLAY else TextKey.QUEST_START))
                }
            }
            route.completed?.let{run->
                TextButton(onClick={resume(run.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.WORLD_OPEN_LAST))}
            }
        }
    }
}

@Composable
private fun SettingArt(setting:String,modifier:Modifier){
    val context=LocalContext.current
    val image=remember(context,setting){
        runCatching{context.assets.open("worlds/$setting.webp").use{
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply{inSampleSize=4})?.asImageBitmap()
        }}.getOrNull()
    }
    if(image!=null)Image(image,null,modifier,contentScale=ContentScale.Crop)
    else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){Text("✧")}
}
