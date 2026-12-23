package fi.vladi.versome.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.Character
import fi.vladi.versome.game.CollectionBrowser
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.*
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
internal fun HeroRoster(catalog:Catalog,results:List<ResultRow>,runs:List<QuestRun>,lang:String,busy:Boolean,
                        open:(String)->Unit,discover:()->Unit){
    Text(tr(lang,TextKey.HERO_ROSTER),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    if(results.isEmpty()){
        Text(tr(lang,TextKey.QUEST_NO_HERO))
        Button(onClick=discover,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.CHOOSE_A_UNIVERSE))}
        return
    }
    Text(tr(lang,TextKey.HERO_ROSTER_DETAIL),style=MaterialTheme.typography.bodyMedium)
    var query by rememberSaveable{mutableStateOf("")}
    var world by rememberSaveable{mutableStateOf("")}
    var worldMenu by remember{mutableStateOf(false)}
    var page by rememberSaveable{mutableIntStateOf(0)}
    val filtered=remember(catalog,results,world,query,lang){CollectionBrowser.history(catalog,results,world.ifBlank{null},query,lang)}
    val byResult=remember(runs){runs.groupBy{it.resultId}}
    OutlinedTextField(query,{query=it.take(100);page=0},label={Text(tr(lang,TextKey.SEARCH_OPENED_CHARACTERS))},
        singleLine=true,modifier=Modifier.fillMaxWidth())
    Box(Modifier.fillMaxWidth()){
        OutlinedButton(onClick={worldMenu=true},modifier=Modifier.fillMaxWidth()){
            Text(catalog.universes.firstOrNull{it.id==world}?.title?.inLanguage(lang)?:tr(lang,TextKey.ALL_WORLDS),Modifier.weight(1f))
            Text("▾")
        }
        DropdownMenu(expanded=worldMenu,onDismissRequest={worldMenu=false}){
            DropdownMenuItem(text={Text(tr(lang,TextKey.ALL_WORLDS))},onClick={world="";page=0;worldMenu=false})
            catalog.universes.forEach{u->DropdownMenuItem(text={Text(u.title.inLanguage(lang))},onClick={world=u.id;page=0;worldMenu=false})}
        }
    }
    Text(tr(lang,TextKey.HERO_ROSTER_COUNT,filtered.size),fontWeight=FontWeight.Bold)
    if(filtered.isEmpty())Text(tr(lang,TextKey.NO_MATCHING_RESULTS))
    val pages=((filtered.size+11)/12).coerceAtLeast(1)
    val current=page.coerceIn(0,pages-1)
    val date=remember(lang){DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.forLanguageTag(lang))}
    filtered.drop(current*12).take(12).forEach { row->
        val character=catalog.character(row.characterId)?:return@forEach
        val progress=remember(row,byResult){AdventureProgress.forResult(row,byResult[row.id].orEmpty())}
        key(row.id){
            Card(onClick={open(row.id)},enabled=!busy){
                Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    Portrait(character,Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)),row.avatarScene(),192)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                        Text(character.name,fontWeight=FontWeight.Bold)
                        Text(catalog.universe(row.universeId).title.inLanguage(lang),style=MaterialTheme.typography.bodySmall)
                        Text(tr(lang,TextKey.HERO_LEVEL,progress.level)+" · "+rarity(lang,character.rarity),color=MaterialTheme.colorScheme.primary)
                        Text(date.format(Date(row.createdAt)),style=MaterialTheme.typography.labelSmall)
                        if(row.avatarScene()!=null)Text(tr(lang,TextKey.PERSONAL_AVATAR),style=MaterialTheme.typography.labelSmall)
                    }
                    Text("›",style=MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
    HeroPagination(current,pages,lang){page=it}
}

@Composable
internal fun HeroProfile(result:ResultRow,character:Character,catalog:Catalog,runs:List<QuestRun>,books:List<BookDraft>,
                         today:LocalDate,lang:String,busy:Boolean,card:()->Unit,adventures:()->Unit,myBooks:()->Unit,openMap:()->Unit,
                         resume:(String)->Unit,start:(String)->Unit) {
    val journal=remember(result,runs,books,today){HeroJournal.build(result,runs,books,today)}
    val progress=journal.progress
    val date=remember(lang){DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT,Locale.forLanguageTag(lang))}
    Text(tr(lang,TextKey.HERO_PROFILE),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Portrait(character,Modifier.size(108.dp).clip(RoundedCornerShape(14.dp)),result.avatarScene(),384)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(character.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                    Text(catalog.universe(result.universeId).title.inLanguage(lang))
                    Text(rarity(lang,character.rarity),fontWeight=FontWeight.Bold)
                    Text(tr(lang,TextKey.HERO_LEVEL,progress.level),style=MaterialTheme.typography.titleMedium)
                }
            }
            Text(tr(lang,TextKey.POWER),fontWeight=FontWeight.Bold)
            Text(character.power.inLanguage(lang))
            Text(tr(lang,TextKey.ORIGIN)+" · "+character.origin.inLanguage(lang),style=MaterialTheme.typography.bodySmall)
            Text(tr(lang,TextKey.HERO_DISCOVERY,date.format(Date(result.createdAt))),style=MaterialTheme.typography.labelSmall)
            OutlinedButton(onClick=card,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text(tr(lang,TextKey.HERO_FULL_CARD))
            }
        }
    }
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(tr(lang,TextKey.HERO_JOURNEY),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            val latest=journal.resume
            val suggested=journal.suggested
            if(latest!=null){
                Text(tr(lang,checkNotNull(QuestEngine.definition(latest.questId)).title),fontWeight=FontWeight.Bold)
                Text(tr(lang,TextKey.QUEST_IN_PROGRESS))
                Button(onClick={resume(latest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.SERIES_RESUME))}
            }else if(suggested!=null){
                Text(tr(lang,TextKey.SERIES_NEXT,tr(lang,suggested.title)))
                Button(onClick={start(suggested.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.QUEST_START))}
            }
            OutlinedButton(onClick=adventures,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text(tr(lang,TextKey.ADVENTURES))
            }
            OutlinedButton(onClick=openMap,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text(tr(lang,TextKey.MULTIVERSE_MAP))
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                HeroCount(progress.completedEpisodes.size,tr(lang,TextKey.HERO_UNIQUE_ADVENTURES),Modifier.weight(1f))
                HeroCount(journal.completedCount,tr(lang,TextKey.HERO_COMPLETED_RUNS),Modifier.weight(1f))
                HeroCount(journal.unfinishedCount,tr(lang,TextKey.HERO_UNFINISHED_RUNS),Modifier.weight(1f))
            }
            OutlinedButton(onClick=myBooks,enabled=!busy,modifier=Modifier.fillMaxWidth()){
                Text(tr(lang,TextKey.BOOK_LIBRARY)+" · "+journal.books.size)
            }
        }
    }
    key(result.id){StoryInventory(progress,lang,initialExpanded=true)}
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            val earned=journal.achievements.filter{it.unlocked}
            Text(tr(lang,TextKey.ACHIEVEMENTS),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(tr(lang,TextKey.OF_UNLOCKED,earned.size,journal.achievements.size),style=MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress={earned.size.toFloat()/journal.achievements.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())
            if(earned.isEmpty())Text(tr(lang,TextKey.HERO_NO_ACHIEVEMENTS),style=MaterialTheme.typography.bodySmall)
            else earned.forEach{badge->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                    Text("🏅")
                    Column(Modifier.weight(1f)){
                        Text(tr(lang,badge.title),fontWeight=FontWeight.Medium)
                        Text(tr(lang,badge.description),style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    Text(tr(lang,TextKey.HERO_HISTORY),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
    if(journal.history.isEmpty())Text(tr(lang,TextKey.HERO_NO_HISTORY))
    var page by rememberSaveable(result.id){mutableIntStateOf(0)}
    val pages=((journal.history.size+7)/8).coerceAtLeast(1)
    val current=page.coerceIn(0,pages-1)
    journal.history.drop(current*8).take(8).forEach { run->
        val quest=checkNotNull(QuestEngine.definition(run.questId))
        val trophy=AdventureProgress.reward(quest,run.path)
        val complete=QuestEngine.complete(quest,run.path)
        key(run.id){
            OutlinedCard(onClick={resume(run.id)},enabled=!busy){
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(tr(lang,quest.title),fontWeight=FontWeight.Bold)
                    Text(tr(lang,if(complete)TextKey.QUEST_FINISHED else TextKey.QUEST_IN_PROGRESS),color=MaterialTheme.colorScheme.primary)
                    trophy?.let{Text(tr(lang,it.title),style=MaterialTheme.typography.bodySmall)}
                    Text(date.format(Date(run.completedAt?:run.createdAt)),style=MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    HeroPagination(current,pages,lang){page=it}
}

@Composable
private fun HeroCount(count:Int,label:String,modifier:Modifier){
    Column(modifier.padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(count.toString(),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
        Text(label,style=MaterialTheme.typography.labelSmall,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
    }
}
@Composable
private fun HeroPagination(page:Int,pages:Int,lang:String,select:(Int)->Unit){
    if(pages>1)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
        TextButton(onClick={select(page-1)},enabled=page>0){Text(tr(lang,TextKey.PREVIOUS))}
        Text(tr(lang,TextKey.BOOK_PAGE,page+1,pages))
        TextButton(onClick={select(page+1)},enabled=page+1<pages){Text(tr(lang,TextKey.NEXT))}
    }
}
