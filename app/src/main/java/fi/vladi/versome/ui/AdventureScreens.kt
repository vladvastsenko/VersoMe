package fi.vladi.versome.ui

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.export.CardFiles
import fi.vladi.versome.export.ComicRenderer
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.export.QuestIllustration
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AdventureHub(catalog: Catalog, results: List<ResultRow>, runs: List<QuestRun>, selectedId: String?,
                          lang: String, busy: Boolean,mission:MissionSummary, select: (String)->Unit, start: (String,String)->Unit,
                          resume: (String)->Unit, delete: (String)->Unit, openBooks:(String)->Unit, campaignBook:(String)->Unit, openHero:(String)->Unit, openMap:(String)->Unit, books:List<BookDraft>, discover: ()->Unit) {
    Text(tr(lang,TextKey.ADVENTURES), style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    val available = results.filter { catalog.character(it.characterId)!=null }
    val selected = available.firstOrNull { it.id==selectedId } ?: available.firstOrNull()
    // Include every saved result with a different look or its own adventure history.
    val withHistory = runs.map { it.resultId }.toSet()
    val heroes = (listOfNotNull(selected)+available.filter { it.id in withHistory || it.avatarScene()!=null }+
        available.distinctBy { it.characterId }).distinctBy { it.id }
    if (selected==null) {
        Text(tr(lang,TextKey.QUEST_NO_HERO))
        Button(onClick=discover,enabled=!busy) { Text(tr(lang,TextKey.CHOOSE_A_UNIVERSE)) }
    } else {
        Text(tr(lang,TextKey.QUEST_CHOOSE_HERO),fontWeight=FontWeight.Bold)
        var expanded by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick={expanded=true},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                val c=catalog.character(selected.characterId)!!
                Portrait(c,Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),selected.avatarScene(),192)
                Spacer(Modifier.width(10.dp)); Text(c.name,Modifier.weight(1f)); Text("▾")
            }
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                heroes.forEach { row ->
                    DropdownMenuItem(text={
                        Column {
                            Text(catalog.character(row.characterId)!!.name)
                            Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,java.util.Locale.forLanguageTag(lang))
                                .format(java.util.Date(row.createdAt)) + if(row.avatarScene()!=null) " · "+tr(lang,TextKey.PERSONAL_AVATAR) else "",
                                style=MaterialTheme.typography.bodySmall)
                        }
                    },
                        onClick={expanded=false;select(row.id)})
                }
            }
        }
        OutlinedButton(onClick={openHero(selected.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.HERO_PROFILE))}
        OutlinedButton(onClick={openMap(selected.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.MULTIVERSE_MAP))}
        MissionBoard(selected,runs,mission,lang,busy,start,resume)
        val selectedCharacter=catalog.character(selected.characterId)!!
        val chapters=remember(selected,runs){QuestSeries.chapters(selected,runs)}
        val next=remember(selected,runs){QuestSeries.nextEpisode(selected,runs)}
        val progress=remember(selected,runs){AdventureProgress.forResult(selected,runs)}
        val mainCompleted=progress.completedEpisodes.count{it in QuestSeries.mainEpisodeIds}
        Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(tr(lang,TextKey.SERIES_TITLE),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Text(tr(lang,TextKey.SERIES_PROGRESS,mainCompleted,QuestSeries.mainEpisodeIds.size))
                LinearProgressIndicator(progress={mainCompleted.toFloat()/QuestSeries.mainEpisodeIds.size},modifier=Modifier.fillMaxWidth())
                if(next!=null) {
                    Text(tr(lang,TextKey.SERIES_NEXT,tr(lang,next.title)),fontWeight=FontWeight.Medium)
                    val unfinished=QuestSeries.unfinished(selected,runs,next.id)
                    Button(onClick={if(unfinished==null)start(selected.id,next.id)else resume(unfinished.id)},
                        enabled=!busy,modifier=Modifier.fillMaxWidth()){
                        Text(tr(lang,if(unfinished==null)TextKey.QUEST_START else TextKey.SERIES_RESUME))
                    }
                } else Text(tr(lang,TextKey.SERIES_COMPLETE),fontWeight=FontWeight.Bold)
            }
        }
        StoryInventory(progress,lang)
        CampaignBoard(selected,selectedCharacter,runs,progress,lang,busy,start,resume,campaignBook)
        WorldAdventures.forWorld(selected.universeId)?.let { quest ->
            val ownRuns=remember(selected,runs,quest.id){runs.filter{it.questId==quest.id && it.belongsTo(selected)}}
            val latest=ownRuns.filter{QuestEngine.complete(quest,it.path)}
                .maxWithOrNull(compareBy<QuestRun>{it.createdAt}.thenBy{it.id})
            val draft=ownRuns.filterNot{QuestEngine.complete(quest,it.path)}
                .maxWithOrNull(compareBy<QuestRun>{it.createdAt}.thenBy{it.id})
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(tr(lang,TextKey.WORLD_ADVENTURE),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
                    Text(tr(lang,quest.title),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    QuestImage(selected.universeId,selectedCharacter,selected.avatarScene(),quest.node("start"),lang)
                    Text(tr(lang,quest.intro))
                    WorldAdventures.requiredReward(quest)?.let { reward ->
                        Text(tr(lang,if(reward in progress.rewards)TextKey.WORLD_BRANCH_OPEN else TextKey.WORLD_BRANCH_LOCK,tr(lang,reward.title)),
                            style=MaterialTheme.typography.bodySmall)
                    }
                    if(draft!=null) Button(onClick={resume(draft.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(tr(lang,TextKey.SERIES_RESUME))
                    }
                    OutlinedButton(onClick={start(selected.id,quest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(tr(lang,if(latest!=null)TextKey.SERIES_REPLAY else TextKey.QUEST_START))
                    }
                    if(latest!=null) TextButton(onClick={resume(latest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(tr(lang,TextKey.WORLD_OPEN_LAST))
                    }
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                Text(tr(lang,TextKey.BOOK_TITLE),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                Button(onClick={openBooks(selected.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.BOOK_LIBRARY))}
                if(chapters.isEmpty())Text(tr(lang,TextKey.BOOK_NO_CHAPTERS))
                else {
                    Text(tr(lang,TextKey.BOOK_CHAPTERS,chapters.size))
                    chapters.forEach { chapter ->
                        Text(tr(lang,TextKey.SERIES_EPISODE,QuestSeries.episodeIds.indexOf(chapter.questId)+1)+
                            " · "+tr(lang,checkNotNull(QuestEngine.definition(chapter.questId)).title))
                    }
                    Text(tr(lang,TextKey.BOOK_LATEST_INFO),style=MaterialTheme.typography.bodySmall)
                    ComicBookControls(selected,selectedCharacter,chapters,true,lang,busy)
                }
            }
        }
        QuestSeries.episodes.forEachIndexed { index,quest ->
            val completed=chapters.any { it.questId==quest.id }
            val unfinished=QuestSeries.unfinished(selected,runs,quest.id)
            val secret=quest.id==QuestSeries.secretId
            val unlocked=AdventureProgress.canStart(quest.id,progress)
            val reveal=unlocked || completed || unfinished!=null
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(if(secret)tr(lang,TextKey.STORY_SECRET) else tr(lang,TextKey.SERIES_EPISODE,index+1),
                        style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    if(reveal) {
                        Text(tr(lang,quest.title),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                        QuestImage(selected.universeId,selectedCharacter,selected.avatarScene(),quest.node("start"),lang)
                        Text(tr(lang,quest.intro))
                    }
                    if(!unlocked) {
                        Text(tr(lang,TextKey.STORY_SECRET_HINT))
                        for(trophy in listOf(StoryReward.PIKO,StoryReward.STAR_LANTERN)){
                            Text(tr(lang,trophy.title)+" · "+tr(lang,if(trophy in progress.rewards)TextKey.UNLOCKED else TextKey.NOT_UNLOCKED),
                                style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    if(secret && unlocked) Text(tr(lang,TextKey.STORY_SECRET_OPEN),color=MaterialTheme.colorScheme.primary)
                    if(completed) Text(tr(lang,TextKey.QUEST_FINISHED),color=MaterialTheme.colorScheme.primary)
                    if(unfinished!=null) Button(onClick={resume(unfinished.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                        Text(tr(lang,TextKey.SERIES_RESUME))
                    }
                    if(unlocked) OutlinedButton(onClick={start(selected.id,quest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(tr(lang,if(completed)TextKey.SERIES_REPLAY else TextKey.QUEST_START))
                    }
                }
            }
        }
    }
    HorizontalDivider()
    Text(tr(lang,TextKey.QUEST_SAVED),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
    val rowsById = remember(results){results.associateBy { it.id }}
    val valid = remember(runs,rowsById){runs.filter{run->rowsById[run.resultId]?.let{run.belongsTo(it)}==true}}
    Text(tr(lang,TextKey.QUEST_BACKUP_COUNT,valid.size),style=MaterialTheme.typography.bodySmall)
    var page by rememberSaveable { mutableIntStateOf(0) }
    val maxPage=((valid.size-1).coerceAtLeast(0))/12
    val current=page.coerceIn(0,maxPage)
    var removing by remember { mutableStateOf<String?>(null) }
    val protected=remember(books){books.flatMap{it.ids()}.toSet()}
    valid.drop(current*12).take(12).forEach { run ->
        val quest=QuestEngine.definition(run.questId)!!
        val completed=QuestEngine.complete(quest,run.path)
        Card(onClick={resume(run.id)},enabled=!busy) {
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(tr(lang,quest.title),fontWeight=FontWeight.Bold)
                    Text(catalog.character(run.characterId)?.name.orEmpty())
                    Text(if(completed)tr(lang,TextKey.QUEST_FINISHED) else tr(lang,TextKey.QUEST_IN_PROGRESS)+" · "+(if(quest.maxDecisions>3)tr(lang,TextKey.WORLD_FRAME,QuestEngine.trace(quest,run.path).size) else tr(lang,TextKey.QUEST_SCENE_OF,QuestEngine.trace(quest,run.path).size,quest.maxDecisions+1)),
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
                    if(run.id in protected)Text(tr(lang,TextKey.BOOK_RUN_PROTECTED),style=MaterialTheme.typography.labelSmall)
                }
                if(run.id !in protected) TextButton(onClick={removing=run.id},enabled=!busy) { Text(tr(lang,TextKey.REMOVE)) }
            }
        }
    }
    if(maxPage>0) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        TextButton(onClick={page=current-1},enabled=current>0){Text(tr(lang,TextKey.PREVIOUS))}
        TextButton(onClick={page=current+1},enabled=current<maxPage){Text(tr(lang,TextKey.NEXT))}
    }
    removing?.let { id ->
        AlertDialog(onDismissRequest={removing=null},title={Text(tr(lang,TextKey.QUEST_DELETE))},
            text={Text(tr(lang,TextKey.QUEST_DELETE_INFO))},confirmButton={TextButton(onClick={removing=null;delete(id)}){Text(tr(lang,TextKey.REMOVE))}},
            dismissButton={TextButton(onClick={removing=null}){Text(tr(lang,TextKey.CANCEL))}})
    }
}

@Composable
internal fun StoryInventory(progress:StoryProgress,lang:String,initialExpanded:Boolean=false) {
    var expanded by rememberSaveable { mutableStateOf(initialExpanded) }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(tr(lang,TextKey.STORY_JOURNAL),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(tr(lang,TextKey.STORY_LEVEL,progress.level,progress.endingCount,progress.possibleEndingCount))
            Text(tr(lang,TextKey.STORY_ITEMS_COUNT,progress.items.size)+" · "+tr(lang,TextKey.STORY_COMPANIONS_COUNT,progress.companions.size))
            if(progress.rewards.isEmpty()) Text(tr(lang,TextKey.STORY_EMPTY),style=MaterialTheme.typography.bodySmall)
            else {
                TextButton(onClick={expanded=!expanded}){Text(tr(lang,if(expanded)TextKey.STORY_HIDE else TextKey.STORY_SHOW))}
                if(expanded) {
                    for((title,rewards) in listOf(TextKey.STORY_ITEMS to progress.items, TextKey.STORY_COMPANIONS to progress.companions)){
                        Text(tr(lang,title),fontWeight=FontWeight.Bold)
                        if(rewards.isEmpty())Text(tr(lang,TextKey.STORY_EMPTY_SECTION),style=MaterialTheme.typography.bodySmall)
                        for(reward in rewards) {
                            Text(tr(lang,reward.title),fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.primary)
                            Text(tr(lang,reward.detail),style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(tr(lang,TextKey.STORY_REPLAY_HINT),style=MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun QuestImage(world: String, character: Character, avatar: AvatarScene?, node: QuestNode, lang: String) {
    val context=LocalContext.current.applicationContext
    val art by produceState<ImageBitmap?>(null,world,character.id,avatar,node.id,node.shot,node.alternate,node.sceneSetting) {
        value=null
        value=withContext(Dispatchers.Default) {
            try { QuestIllustration.render(context,world,character,avatar,node,800).asImageBitmap() }
            catch(e: CancellationException){throw e}
            catch(_: Exception){null}
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(16f/9f).clip(RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center) {
        if(art!=null) Image(art!!,character.name,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Portrait(character,Modifier.fillMaxHeight().aspectRatio(1f),avatar,320)
    }
}

@Composable
internal fun AdventureScene(run: QuestRun, result: ResultRow, character: Character, lang: String, busy: Boolean,runs: List<QuestRun>,mission:MissionSummary,
                            choose: (String)->Unit, comic: ()->Unit) {
    val quest=QuestEngine.definition(run.questId) ?: return
    val panels=QuestEngine.trace(quest,run.path)
    val node=panels.last().node
    Text(tr(lang,quest.title),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(character.name,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
    val progress=remember(result,runs){AdventureProgress.forResult(result,runs)}
    Text(if(quest.maxDecisions>3)tr(lang,TextKey.WORLD_FRAME,panels.size) else tr(lang,TextKey.QUEST_SCENE_OF,panels.size,quest.maxDecisions+1))
    LinearProgressIndicator(progress={if(node.choices.isEmpty())1f else panels.size.toFloat()/(quest.maxDecisions+1)},modifier=Modifier.fillMaxWidth())
    QuestImage(result.universeId,character,result.avatarScene(),node,lang)
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(AdventureProgress.caption(lang,quest,node),style=MaterialTheme.typography.bodyLarge)
            panels.getOrNull(panels.size-2)?.action?.let {
                Text(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    if(node.choices.isEmpty()) {
        Text(tr(lang,TextKey.QUEST_FINISHED),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
        if(run.completionDay==mission.today.toEpochDay() && run.questId==MissionCalendar.dailyQuest(mission.today,result.universeId).id) {
            Text(tr(lang,TextKey.MISSION_DAILY_DONE),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Medium)
        }
        Button(onClick=comic,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.QUEST_READ_COMIC))}
    } else {
        Text(tr(lang,TextKey.QUEST_CHOOSE_ACTION),fontWeight=FontWeight.Bold)
        node.choices.forEach { c ->
            val available=QuestEngine.available(c,progress.rewards)
            OutlinedCard(onClick={choose(c.id)},enabled=!busy && available) {
                Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(tr(lang,c.text),style=MaterialTheme.typography.bodyLarge)
                    c.requiredReward?.let { reward ->
                        Text(tr(lang,if(available)TextKey.WORLD_BRANCH_OPEN else TextKey.WORLD_BRANCH_LOCK,tr(lang,reward.title)),
                            style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ComicScreen(run: QuestRun,result: ResultRow,character: Character,lang: String,series: ()->Unit) {
    val quest=QuestEngine.definition(run.questId) ?: return
    if(!QuestEngine.complete(quest,run.path))return
    Text(tr(lang,TextKey.QUEST_COMIC),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(tr(lang,quest.title),style=MaterialTheme.typography.titleLarge)
    Text(character.name,fontWeight=FontWeight.Bold)
    val panels=QuestEngine.trace(quest,run.path)
    panels.forEachIndexed { index,panel ->
        key(panel.node.id) {
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr(lang,TextKey.QUEST_SCENE_OF,index+1,panels.size),style=MaterialTheme.typography.labelMedium)
                    QuestImage(result.universeId,character,result.avatarScene(),panel.node,lang)
                    Text(AdventureProgress.caption(lang,quest,panel.node))
                    panel.action?.let {
                        Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(16.dp)) {
                            Text(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),Modifier.fillMaxWidth().padding(12.dp),fontWeight=FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
    ComicExportControls(run,result,character,quest,lang)
    HorizontalDivider()
    ComicBookControls(result,character,listOf(run),false,lang,false)
    Button(onClick=series,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.SERIES_OPEN))}
}

@Composable
private fun ComicExportControls(run: QuestRun,result:ResultRow,character:Character,quest:QuestDefinition,lang:String){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var includeAvatar by rememberSaveable(run.id) { mutableStateOf(true) }
    var pendingAvatar by rememberSaveable(run.id) { mutableStateOf(true) }
    fun request(personal:Boolean)=ComicRequest(result.universeId,character,result.avatarScene()?.takeIf{personal},quest,run.path,lang)
    val filename="VersoMe_comic_${quest.id}_${run.id}.png"
    fun perform(action:suspend ()->String) {
        if(busy)return
        busy=true;status=""
        scope.launch {
            try{status=action()}
            catch(e:CancellationException){throw e}
            catch(_:Exception){status=tr(lang,TextKey.COULD_NOT_EXPORT_THE_IMAGE_PLEASE_RETRY)}
            finally{busy=false}
        }
    }
    val document=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        if(uri!=null) {
            val req=request(pendingAvatar)
            perform {
                CardFiles.toDocumentImage(context,uri){ComicRenderer.render(context.applicationContext,req)}
                tr(lang,TextKey.IMAGE_SAVED)
            }
        }
    }
    Text(tr(lang,TextKey.QUEST_EXPORT_COMIC),fontWeight=FontWeight.Bold)
    if(result.avatarScene()!=null) Row(verticalAlignment=Alignment.CenterVertically){
        Text(tr(lang,TextKey.INCLUDE_MY_AVATAR),Modifier.weight(1f)); Switch(checked=includeAvatar,onCheckedChange={includeAvatar=it},enabled=!busy)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button(enabled=!busy,modifier=Modifier.weight(1f),onClick={
            val req=request(includeAvatar)
            if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q) perform {
                CardFiles.toGalleryImage(context,filename){ComicRenderer.render(context.applicationContext,req)}
                tr(lang,TextKey.SAVED_TO_PICTURES_VERSOME)
            } else {pendingAvatar=includeAvatar;document.launch(filename)}
        }){Text(tr(lang,TextKey.SAVE_PNG))}
        OutlinedButton(enabled=!busy,modifier=Modifier.weight(1f),onClick={
            val req=request(includeAvatar)
            perform {
                val uri=CardFiles.shareImage(context,filename){ComicRenderer.render(context.applicationContext,req)}
                context.startActivity(Intent.createChooser(CardFiles.shareIntent(uri),tr(lang,TextKey.QUEST_COMIC)))
                tr(lang,TextKey.CHOOSE_WHERE_TO_SHARE_YOUR_IMAGE)
            }
        }){Text(tr(lang,TextKey.SHARE))}
    }
    if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotBlank()) Text(status,style=MaterialTheme.typography.bodySmall)
}
