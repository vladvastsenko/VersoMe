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
                          lang: String, busy: Boolean, select: (String)->Unit, start: (String,String)->Unit,
                          resume: (String)->Unit, delete: (String)->Unit, discover: ()->Unit) {
    Text(tr(lang,TextKey.ADVENTURES), style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    val available = results.filter { catalog.character(it.characterId)!=null }
    val selected = available.firstOrNull { it.id==selectedId } ?: available.firstOrNull()
    val heroes = (listOfNotNull(selected)+available.distinctBy { it.characterId }).distinctBy { it.id }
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
                    DropdownMenuItem(text={ Text(catalog.character(row.characterId)!!.name) },
                        onClick={expanded=false;select(row.id)})
                }
            }
        }
        QuestEngine.quests.forEach { quest ->
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(tr(lang,quest.title),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                    QuestImage(selected.universeId,catalog.character(selected.characterId)!!,selected.avatarScene(),quest.node("start"),lang)
                    Text(tr(lang,quest.intro))
                    Button(onClick={start(selected.id,quest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        Text(tr(lang,TextKey.QUEST_START))
                    }
                }
            }
        }
    }
    HorizontalDivider()
    Text(tr(lang,TextKey.QUEST_SAVED),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
    val rowsById = remember(results){results.associateBy { it.id }}
    val valid = remember(runs,rowsById){runs.filter{it.valid() && rowsById[it.resultId]?.characterId==it.characterId}}
    Text(tr(lang,TextKey.QUEST_BACKUP_COUNT,valid.size),style=MaterialTheme.typography.bodySmall)
    var page by rememberSaveable { mutableIntStateOf(0) }
    val maxPage=((valid.size-1).coerceAtLeast(0))/12
    val current=page.coerceIn(0,maxPage)
    var removing by remember { mutableStateOf<String?>(null) }
    valid.drop(current*12).take(12).forEach { run ->
        val quest=QuestEngine.definition(run.questId)!!
        val completed=QuestEngine.complete(quest,run.path)
        Card(onClick={resume(run.id)},enabled=!busy) {
            Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(tr(lang,quest.title),fontWeight=FontWeight.Bold)
                    Text(catalog.character(run.characterId)?.name.orEmpty())
                    Text(if(completed)tr(lang,TextKey.QUEST_FINISHED) else tr(lang,TextKey.QUEST_IN_PROGRESS)+" · "+tr(lang,TextKey.QUEST_SCENE_OF,QuestEngine.trace(quest,run.path).size,4),
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
                }
                TextButton(onClick={removing=run.id},enabled=!busy) { Text(tr(lang,TextKey.REMOVE)) }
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
private fun QuestImage(world: String, character: Character, avatar: AvatarScene?, node: QuestNode, lang: String) {
    val context=LocalContext.current.applicationContext
    val art by produceState<ImageBitmap?>(null,world,character.id,avatar,node.id,node.shot,node.alternate) {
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
internal fun AdventureScene(run: QuestRun, result: ResultRow, character: Character, lang: String, busy: Boolean,
                            choose: (String)->Unit, comic: ()->Unit) {
    val quest=QuestEngine.definition(run.questId) ?: return
    val panels=QuestEngine.trace(quest,run.path)
    val node=panels.last().node
    Text(tr(lang,quest.title),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(character.name,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
    Text(tr(lang,TextKey.QUEST_SCENE_OF,panels.size,4))
    LinearProgressIndicator(progress={panels.size/4f},modifier=Modifier.fillMaxWidth())
    QuestImage(result.universeId,character,result.avatarScene(),node,lang)
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr(lang,node.narration),style=MaterialTheme.typography.bodyLarge)
            panels.getOrNull(panels.size-2)?.action?.let {
                Text(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)
            }
        }
    }
    if(node.choices.isEmpty()) {
        Text(tr(lang,TextKey.QUEST_FINISHED),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
        Button(onClick=comic,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.QUEST_READ_COMIC))}
    } else {
        Text(tr(lang,TextKey.QUEST_CHOOSE_ACTION),fontWeight=FontWeight.Bold)
        node.choices.forEach { c ->
            OutlinedCard(onClick={choose(c.id)},enabled=!busy) {
                Text(tr(lang,c.text),Modifier.fillMaxWidth().padding(18.dp),style=MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
internal fun ComicScreen(run: QuestRun,result: ResultRow,character: Character,lang: String) {
    val quest=QuestEngine.definition(run.questId) ?: return
    if(!QuestEngine.complete(quest,run.path))return
    Text(tr(lang,TextKey.QUEST_COMIC),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(tr(lang,quest.title),style=MaterialTheme.typography.titleLarge)
    Text(character.name,fontWeight=FontWeight.Bold)
    QuestEngine.trace(quest,run.path).forEachIndexed { index,panel ->
        key(panel.node.id) {
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text(tr(lang,TextKey.QUEST_SCENE_OF,index+1,4),style=MaterialTheme.typography.labelMedium)
                    QuestImage(result.universeId,character,result.avatarScene(),panel.node,lang)
                    Text(tr(lang,panel.node.narration))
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
