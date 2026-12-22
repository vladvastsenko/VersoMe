package fi.vladi.versome.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.BookCoverTheme
import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.export.ComicBookEdition
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.AdventureProgress
import fi.vladi.versome.quest.QuestEngine

private fun BookDraft.displayTitle(lang:String)=title.ifBlank{tr(lang,TextKey.BOOK_TITLE)}
private fun bookDate(lang:String,stamp:Long)=java.text.DateFormat.getDateTimeInstance(
    java.text.DateFormat.SHORT,java.text.DateFormat.SHORT,java.util.Locale.forLanguageTag(lang)).format(java.util.Date(stamp))

@Composable
internal fun BookLibrary(catalog:Catalog,results:List<ResultRow>,books:List<BookDraft>,filter:String?,lang:String,busy:Boolean,
                         allBooks:()->Unit,newBook:(String)->Unit,read:(String)->Unit,edit:(String)->Unit,
                         copy:(String)->Unit,delete:(String)->Unit,discover:()->Unit) {
    val heroes=remember(results,catalog){results.filter{catalog.character(it.characterId)!=null}}
    val byId=remember(heroes){heroes.associateBy{it.id}}
    val selected=filter?.let{byId[it]}
    var search by rememberSaveable(filter){mutableStateOf("")}
    var page by rememberSaveable(filter,search){mutableIntStateOf(0)}
    var choosing by rememberSaveable{mutableStateOf(false)}
    var removing by rememberSaveable{mutableStateOf<String?>(null)}
    val filtered=remember(books,byId,filter,search,lang,catalog){
        books.filter{book->
            val row=byId[book.resultId]
            row!=null && (filter==null || book.resultId==filter) &&
                (search.isBlank() || book.displayTitle(lang).contains(search.trim(),true) ||
                    catalog.character(row.characterId)?.name?.contains(search.trim(),true)==true)
        }
    }
    Text(tr(lang,TextKey.BOOK_LIBRARY),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    if(selected!=null) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text(checkNotNull(catalog.character(selected.characterId)).name,Modifier.weight(1f),fontWeight=FontWeight.Bold)
            TextButton(onClick=allBooks,enabled=!busy){Text(tr(lang,TextKey.BOOK_ALL_HEROES))}
        }
    }
    if(heroes.isEmpty()){
        Text(tr(lang,TextKey.QUEST_NO_HERO))
        Button(onClick=discover,enabled=!busy){Text(tr(lang,TextKey.CHOOSE_A_UNIVERSE))}
        return
    }
    Button(onClick={if(selected!=null)newBook(selected.id)else choosing=true},enabled=!busy,
        modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.BOOK_NEW))}
    OutlinedTextField(search,{search=it.take(100)},label={Text(tr(lang,TextKey.BOOK_SEARCH))},
        singleLine=true,modifier=Modifier.fillMaxWidth())
    Text(tr(lang,TextKey.BOOK_LIBRARY_COUNT,filtered.size),fontWeight=FontWeight.Bold)
    if(filtered.isEmpty())Text(tr(lang,if(search.isBlank())TextKey.BOOK_LIBRARY_EMPTY else TextKey.BOOK_SEARCH_EMPTY))
    val lastPage=((filtered.size-1).coerceAtLeast(0))/8
    val current=page.coerceIn(0,lastPage)
    filtered.drop(current*8).take(8).forEach { book ->
        val hero=checkNotNull(byId[book.resultId])
        val character=checkNotNull(catalog.character(hero.characterId))
        key(book.bookId){
            Card {
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Portrait(character,Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),hero.avatarScene()?.takeIf{book.includeAvatar},192)
                        Column(Modifier.weight(1f)) {
                            Text(book.displayTitle(lang),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                            Text(character.name)
                            Text(tr(lang,TextKey.BOOK_CHAPTERS,book.ids().size),style=MaterialTheme.typography.bodySmall)
                            if(book.updatedAt>0)Text(bookDate(lang,book.updatedAt),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Button(onClick={read(book.bookId)},enabled=!busy && book.ids().isNotEmpty(),modifier=Modifier.weight(1f)){Text(tr(lang,TextKey.BOOK_READ))}
                        OutlinedButton(onClick={edit(book.bookId)},enabled=!busy,modifier=Modifier.weight(1f)){Text(tr(lang,TextKey.BOOK_EDIT))}
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        TextButton(onClick={copy(book.bookId)},enabled=!busy){Text(tr(lang,TextKey.BOOK_COPY))}
                        TextButton(onClick={removing=book.bookId},enabled=!busy){Text(tr(lang,TextKey.REMOVE))}
                    }
                }
            }
        }
    }
    if(lastPage>0)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick={page=current-1},enabled=current>0){Text(tr(lang,TextKey.PREVIOUS))}
        Text(tr(lang,TextKey.BOOK_PAGE,current+1,lastPage+1))
        TextButton(onClick={page=current+1},enabled=current<lastPage){Text(tr(lang,TextKey.NEXT))}
    }
    if(choosing)HeroBookDialog(heroes,catalog,lang,{choosing=false},{id->choosing=false;newBook(id)})
    books.firstOrNull{it.bookId==removing}?.let { book ->
        AlertDialog(onDismissRequest={removing=null},title={Text(tr(lang,TextKey.BOOK_DELETE))},
            text={Text(tr(lang,TextKey.BOOK_DELETE_INFO,book.displayTitle(lang)))},
            confirmButton={TextButton(onClick={removing=null;delete(book.bookId)},enabled=!busy){Text(tr(lang,TextKey.REMOVE))}},
            dismissButton={TextButton(onClick={removing=null}){Text(tr(lang,TextKey.CANCEL))}})
    }
}

@Composable
private fun HeroBookDialog(heroes:List<ResultRow>,catalog:Catalog,lang:String,dismiss:()->Unit,choose:(String)->Unit){
    var query by rememberSaveable{mutableStateOf("")}
    val shown=remember(heroes,catalog,query){heroes.filter{catalog.character(it.characterId)?.name?.contains(query.trim(),true)==true}}
    AlertDialog(onDismissRequest=dismiss,title={Text(tr(lang,TextKey.QUEST_CHOOSE_HERO))},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedTextField(query,{query=it.take(100)},label={Text(tr(lang,TextKey.SEARCH_OPENED_CHARACTERS))},singleLine=true)
                LazyColumn(Modifier.heightIn(max=320.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    items(shown,key={it.id}){hero->
                        val character=checkNotNull(catalog.character(hero.characterId))
                        OutlinedCard(onClick={choose(hero.id)}){
                            Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Portrait(character,Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)),hero.avatarScene(),192)
                                Column(Modifier.weight(1f)){
                                    Text(character.name,fontWeight=FontWeight.Medium)
                                    Text(bookDate(lang,hero.createdAt),style=MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick=dismiss){Text(tr(lang,TextKey.CANCEL))}})
}

/** A local reader, not a WebView. Each archived path is shown in its saved order. */
@Composable
internal fun BookReader(result:ResultRow,character:Character,runs:List<QuestRun>,draft:BookDraft,lang:String,busy:Boolean,edit:()->Unit){
    val book=remember(result,runs,draft){draft.reconcile(result,runs)}
    val chapters=remember(result,runs,book){book.selectedRuns(result,runs)}
    Text(book.displayTitle(lang),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
    Text(character.name,style=MaterialTheme.typography.titleMedium)
    if(chapters.isEmpty()){
        Text(tr(lang,TextKey.BOOK_NO_CHAPTERS))
        Button(onClick=edit,enabled=!busy){Text(tr(lang,TextKey.BOOK_EDIT))}
        return
    }
    var chapter by rememberSaveable(book.bookId){mutableIntStateOf(-1)}
    var frame by rememberSaveable(book.bookId){mutableIntStateOf(0)}
    val index=chapter.coerceIn(-1,chapters.lastIndex)
    val coverIndex=chapters.indexOfFirst{it.id==book.coverRunId}
    val edition=ComicBookEdition(book.title,checkNotNull(BookCoverTheme.fromId(book.theme)),coverIndex,book.coverPanel)
    val avatar=result.avatarScene()?.takeIf{book.includeAvatar}
    val request=remember(result,character,chapters,edition,avatar,lang){
        ComicBookRequest(chapters.map{run->ComicRequest(result.universeId,character,avatar,
            checkNotNull(QuestEngine.definition(run.questId)),run.path,lang)},false,edition)
    }
    val chapterLabels=chapters.mapIndexed{i,run->tr(lang,TextKey.SERIES_EPISODE,i+1)+" · "+tr(lang,checkNotNull(QuestEngine.definition(run.questId)).title)}
    BookChoice(tr(lang,TextKey.BOOK_CONTENTS),listOf(tr(lang,TextKey.BOOK_PREVIEW_COVER))+chapterLabels,index+1,!busy){chapter=it-1;frame=0}
    if(index<0){
        CoverPreview(request,lang)
        Button(onClick={chapter=0;frame=0},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.BOOK_READ))}
    }else{
        val run=chapters[index]
        val quest=checkNotNull(QuestEngine.definition(run.questId))
        val panels=QuestEngine.trace(quest,run.path)
        val current=frame.coerceIn(0,panels.lastIndex)
        val panel=panels[current]
        Text(tr(lang,TextKey.QUEST_SCENE_OF,current+1,panels.size),style=MaterialTheme.typography.labelMedium)
        key(run.id,panel.node.id){QuestImage(result.universeId,character,avatar,panel.node,lang)}
        Text(AdventureProgress.caption(lang,quest,panel.node),style=MaterialTheme.typography.bodyLarge)
        panel.action?.let {
            Surface(color=MaterialTheme.colorScheme.primaryContainer,shape=RoundedCornerShape(16.dp)){
                Text(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),Modifier.fillMaxWidth().padding(12.dp),fontWeight=FontWeight.Medium)
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(onClick={
                if(current>0)frame=current-1 else if(index==0){chapter=-1;frame=0}
                else {chapter=index-1;val previous=chapters[index-1];frame=QuestEngine.trace(checkNotNull(QuestEngine.definition(previous.questId)),previous.path).lastIndex}
            },enabled=!busy,modifier=Modifier.weight(1f)){Text(tr(lang,TextKey.PREVIOUS))}
            Button(onClick={if(current<panels.lastIndex)frame=current+1 else {chapter=index+1;frame=0}},
                enabled=!busy && (current<panels.lastIndex || index<chapters.lastIndex),modifier=Modifier.weight(1f)){Text(tr(lang,TextKey.NEXT))}
        }
        if(index==chapters.lastIndex && current==panels.lastIndex)Text(tr(lang,TextKey.BOOK_READ_END),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
    }
    HorizontalDivider()
    ComicBookControls(result,character,chapters,false,lang,busy,edition,book.includeAvatar)
    OutlinedButton(onClick=edit,enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.BOOK_EDIT))}
}
