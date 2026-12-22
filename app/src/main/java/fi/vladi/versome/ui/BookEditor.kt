package fi.vladi.versome.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.BookCoverTheme
import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.export.ComicBookEdition
import fi.vladi.versome.export.ComicBookRenderer
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.AdventureProgress
import fi.vladi.versome.quest.QuestEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun BookEditor(result:ResultRow,character:Character,runs:List<QuestRun>,saved:BookDraft,savedOnDisk:Boolean,
                        lang:String,busy:Boolean,save:(BookDraft)->Unit) {
    var title by rememberSaveable(saved.bookId){mutableStateOf(saved.title)}
    var ids by rememberSaveable(saved.bookId){mutableStateOf(saved.chapterIds)}
    var cover by rememberSaveable(saved.bookId){mutableStateOf(saved.coverRunId)}
    var panel by rememberSaveable(saved.bookId){mutableIntStateOf(saved.coverPanel)}
    var theme by rememberSaveable(saved.bookId){mutableStateOf(saved.theme)}
    var personal by rememberSaveable(saved.bookId){mutableStateOf(saved.includeAvatar)}
    val draft=remember(saved,result,runs,title,ids,cover,panel,theme,personal){
        saved.copy(title=title,chapterIds=ids,coverRunId=cover,coverPanel=panel,theme=theme,includeAvatar=personal).reconcile(result,runs)
    }
    fun change(chapters:List<String>){
        val next=draft.withChapters(result,runs,chapters)
        ids=next.chapterIds;cover=next.coverRunId;panel=next.coverPanel
    }
    val chosen=remember(draft,result,runs){draft.selectedRuns(result,runs)}
    val available=remember(result,runs,chosen){BookDraft.completed(result,runs).filter{run->chosen.none{it.id==run.id}}}
    Text(tr(lang,TextKey.BOOK_EDITOR),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(character.name,style=MaterialTheme.typography.titleMedium)
    Text(tr(lang,TextKey.BOOK_EDITOR_DETAIL))
    OutlinedTextField(title,{if(BookDraft.validTitle(it))title=it},label={Text(tr(lang,TextKey.BOOK_EDITOR_TITLE))},
        placeholder={Text(tr(lang,TextKey.BOOK_TITLE))},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth(),
        supportingText={Text("${title.length}/${BookDraft.MAX_TITLE}")})

    Text(tr(lang,TextKey.BOOK_EDITOR_SELECTED,chosen.size,BookDraft.MAX_CHAPTERS),fontWeight=FontWeight.Bold)
    if(chosen.isEmpty())Text(tr(lang,TextKey.BOOK_NO_CHAPTERS))
    chosen.forEachIndexed { index,run ->
        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(tr(lang,TextKey.SERIES_EPISODE,index+1),color=MaterialTheme.colorScheme.primary)
                BookRunLabel(run,lang)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton(onClick={
                        val next=draft.ids().toMutableList();java.util.Collections.swap(next,index,index-1);change(next)
                    },enabled=!busy && index>0){Text(tr(lang,TextKey.BOOK_CHAPTER_MOVE_UP))}
                    TextButton(onClick={
                        val next=draft.ids().toMutableList();java.util.Collections.swap(next,index,index+1);change(next)
                    },enabled=!busy && index<chosen.lastIndex){Text(tr(lang,TextKey.BOOK_CHAPTER_MOVE_DOWN))}
                    TextButton(onClick={change(draft.ids().filter{it!=run.id})},enabled=!busy){Text(tr(lang,TextKey.REMOVE))}
                }
            }
        }
    }

    Text(tr(lang,TextKey.BOOK_EDITOR_AVAILABLE),fontWeight=FontWeight.Bold)
    var page by rememberSaveable(saved.bookId){mutableIntStateOf(0)}
    val lastPage=((available.size-1).coerceAtLeast(0))/8
    val current=page.coerceIn(0,lastPage)
    if(available.isEmpty())Text(tr(lang,TextKey.BOOK_EDITOR_NO_AVAILABLE),style=MaterialTheme.typography.bodySmall)
    available.drop(current*8).take(8).forEach { run ->
        OutlinedCard {
            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){BookRunLabel(run,lang)}
                TextButton(onClick={change(draft.ids()+run.id)},enabled=!busy && chosen.size<BookDraft.MAX_CHAPTERS){
                    Text(tr(lang,TextKey.BOOK_EDITOR_ADD))
                }
            }
        }
    }
    if(lastPage>0)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        TextButton(onClick={page=current-1},enabled=current>0){Text(tr(lang,TextKey.PREVIOUS))}
        TextButton(onClick={page=current+1},enabled=current<lastPage){Text(tr(lang,TextKey.NEXT))}
    }

    if(chosen.isNotEmpty()){
        val coverIndex=chosen.indexOfFirst{it.id==draft.coverRunId}
        val coverRun=chosen[coverIndex]
        val frames=QuestEngine.trace(checkNotNull(QuestEngine.definition(coverRun.questId)),coverRun.path)
        Text(tr(lang,TextKey.BOOK_EDITOR_COVER),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        BookChoice(tr(lang,TextKey.BOOK_EDITOR_COVER_CHAPTER),chosen.indices.map{
            tr(lang,TextKey.SERIES_EPISODE,it+1)+" · "+tr(lang,checkNotNull(QuestEngine.definition(chosen[it].questId)).title)
        },coverIndex,!busy){cover=chosen[it].id;panel=0}
        BookChoice(tr(lang,TextKey.BOOK_EDITOR_COVER_PANEL),frames.indices.map{tr(lang,TextKey.WORLD_FRAME,it+1)},
            draft.coverPanel,!busy){panel=it}
        val themes=BookCoverTheme.entries
        val themeIndex=themes.indexOf(checkNotNull(BookCoverTheme.fromId(draft.theme)))
        BookChoice(tr(lang,TextKey.BOOK_EDITOR_THEME),listOf(tr(lang,TextKey.BOOK_THEME_MIDNIGHT),
            tr(lang,TextKey.BOOK_THEME_AURORA),tr(lang,TextKey.BOOK_THEME_PAPER)),themeIndex,!busy){theme=themes[it].id}
        if(result.avatarScene()!=null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(tr(lang,TextKey.INCLUDE_MY_AVATAR),Modifier.weight(1f))
            Switch(checked=personal,onCheckedChange={personal=it},enabled=!busy)
        }
        val edition=ComicBookEdition(draft.title,themes[themeIndex],coverIndex,draft.coverPanel)
        val book=remember(result,character,chosen,edition,personal,lang){
            ComicBookRequest(chosen.map{run->ComicRequest(result.universeId,character,result.avatarScene()?.takeIf{personal},
                checkNotNull(QuestEngine.definition(run.questId)),run.path,lang)},false,edition)
        }
        Text(tr(lang,TextKey.BOOK_PREVIEW_COVER),fontWeight=FontWeight.Bold)
        CoverPreview(book,lang)
        ComicBookControls(result,character,chosen,false,lang,busy,edition,personal)
    }
    val clean=savedOnDisk && draft==saved
    Text(tr(lang,if(clean)TextKey.BOOK_DRAFT_SAVED else TextKey.BOOK_DRAFT_UNSAVED),style=MaterialTheme.typography.bodySmall)
    Button(onClick={save(draft)},enabled=!busy && !clean,modifier=Modifier.fillMaxWidth()){
        Text(tr(lang,TextKey.BOOK_SAVE_DRAFT))
    }
}

@Composable
private fun BookRunLabel(run:QuestRun,lang:String){
    val quest=checkNotNull(QuestEngine.definition(run.questId))
    Text(tr(lang,quest.title),fontWeight=FontWeight.Bold)
    val ending=QuestEngine.trace(quest,run.path).last().node
    Text(AdventureProgress.caption(lang,quest,ending),style=MaterialTheme.typography.bodySmall)
    Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,
        java.util.Locale.forLanguageTag(lang)).format(java.util.Date(run.createdAt)),style=MaterialTheme.typography.labelSmall)
}

@Composable
internal fun BookChoice(label:String,values:List<String>,selected:Int,enabled:Boolean,onChoice:(Int)->Unit){
    var expanded by remember{mutableStateOf(false)}
    Text(label,style=MaterialTheme.typography.labelLarge)
    Box(Modifier.fillMaxWidth()){
        OutlinedButton(onClick={expanded=true},enabled=enabled,modifier=Modifier.fillMaxWidth()){
            Text(values[selected],Modifier.weight(1f));Text("▾")
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
            values.forEachIndexed{index,value->DropdownMenuItem(text={Text(value)},onClick={expanded=false;onChoice(index)})}
        }
    }
}

@Composable
internal fun CoverPreview(book:ComicBookRequest,lang:String){
    val context=LocalContext.current.applicationContext
    var image by remember(book){mutableStateOf<ImageBitmap?>(null)}
    var failed by remember(book){mutableStateOf(false)}
    LaunchedEffect(book){
        delay(250)
        try{
            image=withContext(Dispatchers.Default){ComicBookRenderer.previewCover(context,book).asImageBitmap()}
        }catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        if(failed)Text(tr(lang,TextKey.BOOK_PREVIEW_ERROR))
        else image?.let{Image(it,tr(lang,TextKey.BOOK_PREVIEW_COVER),Modifier.widthIn(max=420.dp).fillMaxWidth().aspectRatio(595f/842f))}
            ?: CircularProgressIndicator(Modifier.padding(24.dp))
    }
}
