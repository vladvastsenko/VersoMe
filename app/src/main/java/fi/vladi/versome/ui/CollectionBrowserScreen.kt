package fi.vladi.versome.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CollectionBrowserScreen(catalog: Catalog, results: List<ResultRow>, favorites: Set<String>,
    lang: String, busy: Boolean, showResult: (ResultRow) -> Unit, toggleFavorite: (String) -> Unit,
    startWorld: (String) -> Unit) {
    var mode by rememberSaveable { mutableStateOf(CollectionMode.OPENED.name) }
    var world by rememberSaveable { mutableStateOf("") }
    var rarityFilter by rememberSaveable { mutableStateOf("") }
    var order by rememberSaveable { mutableStateOf(CollectionOrder.RECENT.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val entries = remember(catalog,results,favorites) { CollectionBrowser.entries(catalog,results,favorites) }
    val filtered = remember(entries,mode,world,rarityFilter,order,query,lang) {
        CollectionBrowser.filter(entries,CollectionMode.valueOf(mode),world.ifBlank { null },rarityFilter.ifBlank { null },
            query,CollectionOrder.valueOf(order),lang)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(CollectionMode.OPENED to tr(lang,"Opened","Открытые"),
                CollectionMode.ALL to tr(lang,"All","Все"),
                CollectionMode.FAVORITES to tr(lang,"Favorites","Избранные")).forEach { (key,label) ->
                FilterChip(selected = mode == key.name, onClick = { mode = key.name; page = 0 },
                    label = { Text(label, maxLines = 1) })
            }
        }
        OutlinedTextField(query,{ query = it.take(100); page = 0 }, singleLine = true,
            label = { Text(tr(lang,"Search opened characters","Поиск открытых персонажей")) },
            modifier = Modifier.fillMaxWidth(), trailingIcon = {
                if(query.isNotEmpty()) TextButton(onClick = { query = ""; page = 0 }) { Text("×") }
            })
        ChoiceMenu(tr(lang,"Universe","Вселенная"),world,listOf("" to tr(lang,"All worlds","Все вселенные")) +
            catalog.universes.map { it.id to it.title.inLanguage(lang) },Modifier.fillMaxWidth()) { world = it; page = 0 }
        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceMenu(tr(lang,"Rarity","Редкость"),rarityFilter,
                listOf("" to tr(lang,"Any","Любая")) + listOf("legendary","epic","rare","common").map { it to rarity(lang,it) },
                Modifier.weight(1f)) { rarityFilter = it; page = 0 }
            ChoiceMenu(tr(lang,"Sort","Сортировка"),order,listOf(
                CollectionOrder.RECENT.name to tr(lang,"Recent","Недавние"),
                CollectionOrder.NAME.name to tr(lang,"Name","Имя"),
                CollectionOrder.RARITY.name to tr(lang,"Rarity","Редкость")
            ),Modifier.weight(1f)) { order = it; page = 0 }
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            Text(tr(lang,"Found: ${filtered.size}","Найдено: ${filtered.size}"),Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
            if(world.isNotBlank() || rarityFilter.isNotBlank() || query.isNotBlank())
                TextButton(onClick={world="";rarityFilter="";query="";page=0}) { Text(tr(lang,"Clear filters","Сбросить фильтры")) }
        }
        val count = ((filtered.size + 23)/24).coerceAtLeast(1)
        val current = page.coerceIn(0,count-1)
        if(filtered.isEmpty()) Text(if(entries.none{it.opened})
            tr(lang,"Complete your first test to get a card.","Пройди первый тест, чтобы получить карточку.")
            else tr(lang,"No cards match these filters.","Нет карточек, соответствующих фильтрам."))
        Pagination(current,count,lang){page=it}
        filtered.drop(current*24).take(24).forEach { entry ->
            val row=entry.latest
            if(row!=null) {
                Card(onClick={showResult(row)},enabled=!busy) {
                    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Portrait(entry.character,Modifier.size(70.dp).clip(RoundedCornerShape(10.dp)),row.avatarScene(),192)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text(entry.character.name,fontWeight=FontWeight.Bold)
                            Text(entry.universe.title.inLanguage(lang),style=MaterialTheme.typography.bodySmall)
                            Text(rarity(lang,entry.character.rarity),color=MaterialTheme.colorScheme.primary)
                            Text(tr(lang,"Discovered: ${entry.visits}×","Открытий: ${entry.visits}"),style=MaterialTheme.typography.labelSmall)
                        }
                        FavoriteButton(entry.favorite,busy,lang){toggleFavorite(entry.character.id)}
                    }
                }
            } else {
                // No name, portrait, species, or story until the result has been discovered.
                Card(onClick={startWorld(entry.universe.id)},enabled=!busy,
                    colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(64.dp),contentAlignment=Alignment.Center){Text("🔒",fontSize=28.sp)}
                        Column(Modifier.weight(1f)) {
                            Text(tr(lang,"Undiscovered character","Неоткрытый персонаж"),fontWeight=FontWeight.Bold)
                            Text(entry.universe.title.inLanguage(lang),style=MaterialTheme.typography.bodySmall)
                            Text(rarity(lang,entry.character.rarity),style=MaterialTheme.typography.labelMedium)
                        }
                        Text("›",fontSize=24.sp)
                    }
                }
            }
        }
        Pagination(current,count,lang){page=it}
    }
}

@Composable
internal fun FavoriteButton(favorite: Boolean,busy: Boolean,lang: String,onToggle: () -> Unit) {
    val label = if(favorite) tr(lang,"Remove from favorites","Убрать из избранного")
        else tr(lang,"Add to favorites","В избранное")
    IconButton(onClick=onToggle,enabled=!busy) {
        Text(if(favorite) "★" else "☆",fontSize=27.sp,
            color=if(favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier=Modifier.favoriteDescription(label))
    }
}

@Composable
internal fun HistoryBrowser(catalog: Catalog, results: List<ResultRow>, lang: String,busy: Boolean,showResult:(ResultRow)->Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var world by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableIntStateOf(0) }
    val filtered=remember(catalog,results,world,query,lang){CollectionBrowser.history(catalog,results,world.ifBlank{null},query,lang)}
    OutlinedTextField(query,{query=it.take(100);page=0},label={Text(tr(lang,"Search history","Поиск по истории"))},
        modifier=Modifier.fillMaxWidth(),singleLine=true,trailingIcon={if(query.isNotBlank())TextButton(onClick={query="";page=0}){Text("×")}})
    ChoiceMenu(tr(lang,"Universe","Вселенная"),world,listOf("" to tr(lang,"All worlds","Все вселенные"))+
        catalog.universes.map{it.id to it.title.inLanguage(lang)},Modifier.fillMaxWidth()){world=it;page=0}
    Text(tr(lang,"Results: ${filtered.size}","Результатов: ${filtered.size}"),style=MaterialTheme.typography.bodyMedium)
    val pages=((filtered.size+29)/30).coerceAtLeast(1)
    val current=page.coerceIn(0,pages-1)
    Pagination(current,pages,lang){page=it}
    if(filtered.isEmpty())Text(tr(lang,"No matching results.","Нет подходящих результатов."))
    val format=remember(lang){DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,Locale.forLanguageTag(lang))}
    filtered.drop(current*30).take(30).forEach{row->
        val character=catalog.character(row.characterId) ?: return@forEach
        Card(onClick={showResult(row)},enabled=!busy) {
            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(12.dp)){
                Portrait(character,Modifier.size(66.dp).clip(RoundedCornerShape(10.dp)),row.avatarScene(),192)
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text(character.name,fontWeight=FontWeight.Bold)
                    Text(catalog.universe(row.universeId).title.inLanguage(lang),style=MaterialTheme.typography.bodySmall)
                    Text(rarity(lang,character.rarity),color=MaterialTheme.colorScheme.primary)
                    Text(format.format(Date(row.createdAt)),style=MaterialTheme.typography.labelSmall)
                    if(row.avatarScene()!=null)Text(tr(lang,"Personal avatar","Персональный аватар"),style=MaterialTheme.typography.labelSmall)
                }
                Text("›",fontSize=24.sp)
            }
        }
    }
    Pagination(current,pages,lang){page=it}
}

@Composable
private fun ChoiceMenu(label:String,selected:String,choices:List<Pair<String,String>>,modifier:Modifier,select:(String)->Unit){
    var expanded by remember { mutableStateOf(false) }
    Box(modifier){
        OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()){
            Column(Modifier.weight(1f)){
                Text(label,style=MaterialTheme.typography.labelSmall)
                Text(choices.firstOrNull{it.first==selected}?.second.orEmpty(),style=MaterialTheme.typography.bodyMedium)
            }
            Text("▾")
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}){
            choices.forEach{(key,value)->DropdownMenuItem(text={Text(value)},onClick={select(key);expanded=false})}
        }
    }
}
@Composable
private fun Pagination(page:Int,pages:Int,lang:String,select:(Int)->Unit){
    if(pages>1) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick={select(page-1)},enabled=page>0){Text(tr(lang,"Previous","Назад"))}
        Text("${page+1} / $pages",style=MaterialTheme.typography.bodyMedium)
        TextButton(onClick={select(page+1)},enabled=page+1<pages){Text(tr(lang,"Next","Далее"))}
    }
}
private fun Modifier.favoriteDescription(label:String):Modifier = this.semantics { contentDescription = label }
