package fi.vladi.versome.ui

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.graphics.BitmapFactory
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fi.vladi.versome.R
import fi.vladi.versome.Page
import fi.vladi.versome.VersoViewModel
import fi.vladi.versome.BuildConfig
import fi.vladi.versome.ads.*
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.*
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.quest.MissionCalendar
import kotlinx.coroutines.delay
import java.time.LocalDate

private val Night = Color(0xFF111127)
private val Violet = Color(0xFF8055E7)
private val Cyan = Color(0xFF52E7F2)
private val dark = darkColorScheme(primary = Color(0xFFC4AEFF), secondary = Cyan, background = Night,
    surface = Color(0xFF1F1E38), surfaceVariant = Color(0xFF2C2949), onBackground = Color(0xFFF6F4FF))
private val light = lightColorScheme(primary = Color(0xFF6543BD), secondary = Color(0xFF006B75),
    background = Color(0xFFF8F5FF), surface = Color.White, surfaceVariant = Color(0xFFEDE7FA))
private fun accent(value: String) = runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(Violet)

internal fun rarity(lang: String, value: String): String = when (value) {
    "rare" -> tr(lang, TextKey.RARE_2)
    "epic" -> tr(lang, TextKey.EPIC_2)
    "legendary" -> tr(lang, TextKey.LEGENDARY_2)
    else -> tr(lang, TextKey.COMMON_2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersoApp(vm: VersoViewModel, ads: Ads, onExit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val runs by vm.questRuns.collectAsStateWithLifecycle()
    val books by vm.books.collectAsStateWithLifecycle()
    val currentRun = runs.firstOrNull { it.id==state.questRunId }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while(true) { today=LocalDate.now(); delay(15_000L) }
    }
    val mission=remember(today,results,runs){MissionCalendar.summary(today,results,runs)}
    val online by vm.online.collectAsStateWithLifecycle()
    val lang = settings.language
    var splash by remember { mutableStateOf(true) }
    var discardDialog by remember { mutableStateOf(false) }
    val pageState = rememberSaveableStateHolder()
    LaunchedEffect(Unit) { delay(2000); splash = false }
    LaunchedEffect(online) { if (online) ads.refreshConsent() }
    LaunchedEffect(state.result?.id, state.freshResult) {
        if (state.freshResult) state.result?.let { ads.completed(it.id) }
    }
    val darkTheme = settings.theme == "dark" || (settings.theme == "system" && isSystemInDarkTheme())
    MaterialTheme(colorScheme = if (darkTheme) dark else light) {
        if (splash) {
            Box(Modifier.fillMaxSize().background(Night), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Image(painterResource(R.drawable.versome_icon), null, Modifier.size(112.dp))
                    Text("VersoMe", color = Color.White, fontWeight = FontWeight.Black, fontSize = 39.sp)
                    Text(tr(lang, TextKey.SLOGAN), color = Cyan)
                    Text(greeting(lang, settings.name), color = Color.White)
                }
            }
        } else {
            fun goHome() {
                if(state.page == Page.AVATAR) { vm.cancelAvatar(); return }
                val new = state.page == Page.RESULT && state.freshResult
                vm.back()
                if (new && !state.busy) ads.afterResult(online)
            }
            BackHandler(state.page != Page.HOME) { goHome() }
            Scaffold(
                topBar = { TopAppBar(
                    title = { Text("VersoMe", fontWeight = FontWeight.ExtraBold) },
                    navigationIcon = {
                        if (state.page != Page.HOME) TextButton(onClick = { goHome() }) { Text("‹") }
                        else Image(painterResource(R.drawable.versome_icon), null, Modifier.padding(8.dp).size(36.dp))
                    },
                    actions = { TextButton(onClick = { vm.navigate(Page.SETTINGS) }, enabled = !state.busy) { Text("⚙", fontSize = 25.sp) } }
                ) },
                bottomBar = {
                    if (state.page in setOf(Page.HOME, Page.UNIVERSES, Page.COLLECTION, Page.HISTORY)) {
                        Column {
                            if (ads.ready && online && state.page in setOf(Page.HOME, Page.COLLECTION)) {
                                val width = LocalConfiguration.current.screenWidthDp
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Banner(width, Modifier.heightIn(min = 50.dp))
                                }
                            }
                            NavigationBar {
                                listOf(
                                    Triple(Page.HOME, "⌂", tr(lang, TextKey.HOME)),
                                    Triple(Page.UNIVERSES,"✦",tr(lang, TextKey.WORLDS)),
                                    Triple(Page.COLLECTION,"▧",tr(lang, TextKey.COLLECTION)),
                                    Triple(Page.HISTORY,"◷",tr(lang, TextKey.HISTORY))
                                ).forEach { (page, icon, label) ->
                                    NavigationBarItem(selected = state.page == page, onClick = { vm.navigate(page) },
                                        icon = { Text(icon, fontSize = 24.sp) }, label = { Text(label, maxLines = 1) },
                                        enabled = !state.busy)
                                }
                            }
                        }
                    }
                }
            ) { inset ->
                Box(Modifier.fillMaxSize().padding(inset), contentAlignment = Alignment.TopCenter) {
                    if (state.page == Page.AVATAR && state.avatarDraft != null) {
                        val draft=state.avatarDraft!!
                        val world=vm.catalog.universe(draft.previewWorldId ?: draft.worldId ?: "heroes")
                        AvatarStudio(draft,draft.previewCharacterId ?: world.characters.first().id,world.id,settings.appearance,lang,state.busy,state.error!=null,
                            vm::editAppearance,vm::continueAvatar,vm::cancelAvatar)
                    } else {
                    val scroll = rememberScrollState()
                    LaunchedEffect(state.page, state.session?.answers?.size,currentRun?.path) { scroll.scrollTo(0) }
                    Column(Modifier.widthIn(max = 880.dp).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (!online && state.page !in setOf(Page.QUIZ,Page.RESULT,Page.QUEST,Page.COMIC)) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr(lang, TextKey.INTERNET_REQUIRED_FOR_NEW_TESTS_SAVED_CARDS_REMAIN_AVAI), Modifier.weight(1f))
                                    TextButton(onClick = vm::retryNetwork) { Text(tr(lang, TextKey.RETRY)) }
                                }
                            }
                        }
                        if (state.error != null) Text(tr(lang, if(state.error=="book_reference") TextKey.BOOK_RUN_PROTECTED else if(state.page in setOf(Page.ADVENTURES,Page.QUEST,Page.COMIC,Page.BOOK_LIBRARY,Page.BOOK_EDITOR,Page.BOOK_READER,Page.HERO_PROFILE,Page.MULTIVERSE_MAP)) TextKey.COULD_NOT_SAVE_YOUR_CHOICE_PLEASE_RETRY else TextKey.COULD_NOT_SAVE_OR_RESTORE_THE_TEST_PLEASE_TRY_AGAIN), color = MaterialTheme.colorScheme.error)
                        when (state.page) {
                            Page.HOME -> {
                                Text(greeting(lang, settings.name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF402677), Color(0xFF225D81))), RoundedCornerShape(24.dp)).padding(24.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(tr(lang, TextKey.WHO_ARE_YOU_IN_ANOTHER_UNIVERSE), fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                                        Text(tr(lang, TextKey.SLOGAN), color = Color(0xFFDCE0FF))
                                        Button(onClick = { vm.navigate(Page.UNIVERSES) }, enabled = !state.busy) { Text(tr(lang, TextKey.CHOOSE_A_UNIVERSE)) }
                                    }
                                }
                                if (state.session != null) {
                                    Button(onClick = vm::resume, modifier = Modifier.fillMaxWidth(), enabled = !state.busy) { Text(tr(lang, TextKey.RESUME_TEST)) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MenuTile("✧", tr(lang, TextKey.RANDOM_TEST), Modifier.weight(1f), !state.busy, vm::random)
                                    MenuTile("▧", tr(lang, TextKey.MY_COLLECTION), Modifier.weight(1f), !state.busy) { vm.navigate(Page.COLLECTION) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MenuTile("◈", tr(lang, TextKey.COMPARE_CHARACTERS_2), Modifier.weight(1f), !state.busy) { vm.navigate(Page.COMPARE) }
                                    MenuTile("🏆", tr(lang, TextKey.ACHIEVEMENTS), Modifier.weight(1f), !state.busy) { vm.navigate(Page.ACHIEVEMENTS) }
                                }
                                Card(onClick={vm.navigate(Page.HEROES)},enabled=!state.busy,
                                    colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)){
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                        val recent=results.firstOrNull{vm.catalog.character(it.characterId)!=null}
                                        val character=recent?.let{vm.catalog.character(it.characterId)}
                                        if(character!=null)Portrait(character,Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)),recent?.avatarScene(),192)
                                        else Text("✧",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){
                                            Text(tr(lang,TextKey.HERO_ROSTER),fontWeight=FontWeight.Bold)
                                            Text(tr(lang,TextKey.HERO_ROSTER_COUNT,results.size),style=MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                Card(onClick={vm.openAdventures()},enabled=!state.busy,
                                    colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                        Text("✦",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){
                                            Text(tr(lang,TextKey.ADVENTURES),fontWeight=FontWeight.Bold)
                                            Text(tr(lang,if(mission.dailyDone)TextKey.MISSION_DAILY_DONE else TextKey.MISSION_DAILY),style=MaterialTheme.typography.bodyMedium)
                                            Text(tr(lang,TextKey.MISSION_HOME_WEEK,mission.weeklyCount.coerceAtMost(mission.weeklyGoal.target),mission.weeklyGoal.target),style=MaterialTheme.typography.bodySmall)
                                        }
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                Card(onClick={vm.openMap()},enabled=!state.busy) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                        Text("◎",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){
                                            Text(tr(lang,TextKey.MULTIVERSE_MAP),fontWeight=FontWeight.Bold)
                                            Text(tr(lang,TextKey.MAP_SUBTITLE),style=MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                Card(onClick={vm.openBookLibrary()},enabled=!state.busy) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                        Text("▤",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){
                                            Text(tr(lang,TextKey.BOOK_LIBRARY),fontWeight=FontWeight.Bold)
                                            Text(tr(lang,TextKey.BOOK_LIBRARY_COUNT,books.size),style=MaterialTheme.typography.bodyMedium)
                                        }
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                Card(onClick = vm::openAvatarStudio, enabled = !state.busy,
                                    colors = CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                        Text("✧",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){Text(tr(lang, TextKey.AVATAR_STUDIO),fontWeight=FontWeight.Bold);Text(tr(lang, TextKey.CREATE_OR_EDIT_YOUR_APPEARANCE),style=MaterialTheme.typography.bodyMedium)}
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                CollectionFeatures.daily(vm.catalog,today)?.let { daily ->
                                    DailyCard(daily, lang, !state.busy && state.session == null) { vm.start(daily.universe.id) }
                                }
                                val total = vm.catalog.universes.sumOf { it.characters.size }
                                val collected = results.map { it.characterId }.distinct().size
                                Text(tr(lang, TextKey.COLLECTION_2, collected, total), fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(progress = { collected.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                                Text(tr(lang, TextKey.FICTIONAL_ENTERTAINMENT_ONLY_NOT_A_PSYCHOLOGICAL_TEST), style = MaterialTheme.typography.bodySmall)
                            }
                            Page.UNIVERSES -> {
                                Text(tr(lang, TextKey.CHOOSE_YOUR_UNIVERSE), style = MaterialTheme.typography.headlineSmall)
                                if (state.session != null) {
                                    Button(onClick = vm::resume, enabled = !state.busy) { Text(tr(lang, TextKey.RESUME_CURRENT_TEST)) }
                                    OutlinedButton(onClick = { discardDialog = true }, enabled = !state.busy) { Text(tr(lang, TextKey.DISCARD_UNFINISHED_TEST)) }
                                }
                                vm.catalog.universes.forEach { u ->
                                    Card(onClick = { vm.start(u.id) }, enabled = !state.busy,
                                        colors = CardDefaults.cardColors(containerColor = accent(u.color).copy(alpha = 0.18f))) {
                                        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            WorldArt(u, Modifier.size(82.dp).clip(RoundedCornerShape(14.dp)))
                                            Column(Modifier.weight(1f)) {
                                                Text(u.title.inLanguage(lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                                Text(tr(lang, TextKey.CHARACTERS, u.characters.size))
                                            }
                                            Text("›", fontSize = 30.sp)
                                        }
                                    }
                                }
                            }
                            Page.AVATAR -> Unit // Studio has its own responsive layout above.
                            Page.QUIZ -> {
                                val session = state.session
                                if (session != null) {
                                    val universe = vm.catalog.universe(session.universeId)
                                    val questions = QuizEngine.questions(universe, session)
                                    val index = session.answers.size
                                    if (index < questions.size) {
                                        val q = questions[index]
                                        Text(universe.title.inLanguage(lang), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Text(tr(lang, TextKey.QUESTION_OF, index+1, questions.size))
                                        LinearProgressIndicator(progress = { index.toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
                                        Text(q.text.inLanguage(lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        QuizEngine.displayedAnswers(q, session).forEach { answer ->
                                            OutlinedCard(onClick = { vm.answer(answer.id) }, enabled = !state.busy) {
                                                Text(answer.text.inLanguage(lang), Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.bodyLarge)
                                            }
                                        }
                                        if(index>0) OutlinedButton(onClick=vm::previousAnswer,enabled=!state.busy,modifier=Modifier.fillMaxWidth()) {
                                            Text(tr(lang, TextKey.PREVIOUS_QUESTION))
                                        }
                                        if (!online) Text(tr(lang, TextKey.CONNECTION_LOST_YOU_CAN_FINISH_THIS_SAVED_TEST), style = MaterialTheme.typography.bodySmall)
                                    } else if (!state.busy) {
                                        Text(tr(lang, TextKey.YOUR_ANSWERS_ARE_SAVED))
                                        Button(onClick = vm::retryResult) { Text(tr(lang, TextKey.RETRY_RESULT)) }
                                    }
                                }
                            }
                            Page.RESULT -> {
                                val result = state.result
                                val character = result?.let { vm.catalog.character(it.characterId) }
                                if (result != null && character != null) {
                                    var revealed by remember(result.id) { mutableStateOf(!state.freshResult) }
                                    LaunchedEffect(result.id) { delay(420); revealed = true }
                                    AnimatedVisibility(visible = revealed) {
                                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                            Button(onClick={vm.openHero(result.id);if(state.freshResult)ads.afterResult(online)},enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                                Text(tr(lang,TextKey.HERO_PROFILE))
                                            }
                                            CharacterCard(character, lang, settings.name, result.avatarScene())
                                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                                Text(if(character.id in settings.favorites) tr(lang, TextKey.IN_FAVORITES) else tr(lang, TextKey.ADD_TO_FAVORITES_2),Modifier.weight(1f))
                                                FavoriteButton(character.id in settings.favorites,state.busy,lang){vm.toggleFavorite(character.id)}
                                            }
                                            CardExportControls(character, lang, settings.name, result.avatarScene())
                                            if(result.avatarScene()!=null) OutlinedButton(onClick=vm::reuseResultAppearance,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                                Text(tr(lang, TextKey.REUSE_THIS_APPEARANCE))
                                            }
                                        }
                                    }
                                    if (!revealed) {
                                        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                    Button(onClick = { goHome() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text(if(state.resultOrigin==Page.HOME)tr(lang, TextKey.BACK_TO_HOME)else tr(lang, TextKey.BACK)) }
                                    Text(tr(lang, TextKey.SAVED_AUTOMATICALLY_ALL_STATISTICS_ARE_FICTIONAL), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Page.COLLECTION -> {
                                Text(tr(lang, TextKey.MY_COLLECTION),style=MaterialTheme.typography.headlineSmall)
                                var showProgress by rememberSaveable { mutableStateOf(false) }
                                val total=vm.catalog.universes.sumOf{it.characters.size}
                                val distinct=CollectionFeatures.unlocked(vm.catalog,results).size
                                Card {
                                    Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Text(tr(lang, TextKey.COLLECTED_2, distinct, total),fontWeight=FontWeight.Bold)
                                        LinearProgressIndicator(progress={distinct.toFloat()/total.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())
                                        TextButton(onClick={showProgress=!showProgress}){
                                            Text(if(showProgress)tr(lang, TextKey.HIDE_STATISTICS)else tr(lang, TextKey.COLLECTION_STATISTICS))
                                        }
                                    }
                                }
                                if(showProgress) ProgressSummary(vm.catalog,results,lang)
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    OutlinedButton(onClick={vm.navigate(Page.COMPARE)},modifier=Modifier.weight(1f),enabled=!state.busy){Text(tr(lang, TextKey.COMPARE))}
                                    OutlinedButton(onClick={vm.navigate(Page.ACHIEVEMENTS)},modifier=Modifier.weight(1f),enabled=!state.busy){Text(tr(lang, TextKey.ACHIEVEMENTS))}
                                }
                                pageState.SaveableStateProvider("collection-browser") {
                                    CollectionBrowserScreen(vm.catalog,results,settings.favorites,lang,state.busy,vm::showResult,vm::toggleFavorite,vm::start)
                                }
                            }
                            Page.HISTORY -> {
                                Text(tr(lang, TextKey.TEST_HISTORY),style=MaterialTheme.typography.headlineSmall)
                                pageState.SaveableStateProvider("history-browser") {
                                    HistoryBrowser(vm.catalog,results,lang,state.busy,vm::showResult)
                                }
                            }
                            Page.HEROES -> pageState.SaveableStateProvider("hero-roster"){
                                HeroRoster(vm.catalog,results,runs,lang,state.busy,vm::openHero,{vm.navigate(Page.UNIVERSES)})
                            }
                            Page.HERO_PROFILE -> {
                                val hero=results.firstOrNull{it.id==state.heroResultId}
                                val character=hero?.let{vm.catalog.character(it.characterId)}
                                if(hero!=null && character!=null)HeroProfile(hero,character,vm.catalog,runs,books,today,lang,state.busy,
                                    {vm.showResult(hero)},{vm.openAdventures(hero.id)},{vm.openBookLibrary(hero.id)},{vm.openMap(hero.id)},vm::openQuest,
                                    {questId->vm.startQuest(hero.id,questId)})
                                else TextButton(onClick=vm::back){Text(tr(lang,TextKey.BACK))}
                            }
                            Page.ADVENTURES -> AdventureHub(vm.catalog,results,runs,state.questResultId,lang,state.busy,mission,
                                vm::selectQuestHero,vm::startQuest,vm::openQuest,vm::deleteQuest,vm::openBookLibrary,vm::newCampaignBook,vm::openHero,vm::openMap,books,{vm.navigate(Page.UNIVERSES)})
                            Page.MULTIVERSE_MAP -> pageState.SaveableStateProvider("multiverse-map"){
                                MultiverseScreen(vm.catalog,results,runs,state.mapResultId,lang,state.busy,
                                    vm::selectMapHero,vm::startQuest,vm::openQuest,{vm.navigate(Page.UNIVERSES)})
                            }
                            Page.BOOK_LIBRARY -> {
                                BookLibrary(vm.catalog,results,books,state.bookLibraryFilter,lang,state.busy,vm::showAllBooks,vm::newBook,
                                    vm::readBook,vm::editBook,vm::copyBook,vm::deleteBook,{vm.navigate(Page.UNIVERSES)})
                            }
                            Page.BOOK_EDITOR,Page.BOOK_READER -> {
                                val draft=state.bookDraft
                                val hero=results.firstOrNull{it.id==draft?.resultId}
                                val character=hero?.let{vm.catalog.character(it.characterId)}
                                if(draft!=null && hero!=null && character!=null){
                                    if(state.page==Page.BOOK_READER)BookReader(hero,character,runs,draft,lang,state.busy){vm.editBook(draft.bookId)}
                                    else BookEditor(hero,character,runs,draft,state.bookSaved,lang,state.busy,vm::saveBookDraft)
                                }
                                else TextButton(onClick=vm::back){Text(tr(lang,TextKey.BACK))}
                            }
                            Page.QUEST,Page.COMIC -> {
                                val run = currentRun
                                val hero = run?.let { r -> results.firstOrNull { it.id==r.resultId && it.characterId==r.characterId } }
                                val character = hero?.let { vm.catalog.character(it.characterId) }
                                if(run!=null && hero!=null && character!=null && run.belongsTo(hero)){
                                    if(state.page==Page.COMIC) ComicScreen(run,hero,character,lang){vm.openAdventures(hero.id)}
                                    else AdventureScene(run,hero,character,lang,state.busy,runs,mission,
                                        {choice->vm.chooseQuest(run.id,run.path,choice)},vm::showComic)
                                } else {
                                    CircularProgressIndicator()
                                    TextButton(onClick=vm::back){Text(tr(lang,TextKey.BACK))}
                                }
                            }
                            Page.COMPARE -> CompareScreen(vm.catalog, results, lang)
                            Page.ACHIEVEMENTS -> AchievementsScreen(vm.catalog, results, mission, lang)
                            Page.SETTINGS -> {
                                Text(tr(lang, TextKey.SETTINGS), style = MaterialTheme.typography.headlineSmall)
                                var name by remember(settings.name) { mutableStateOf(settings.name) }
                                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr(lang, TextKey.NAME)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(onClick = { vm.setName(name) }) { Text(tr(lang, TextKey.SAVE_NAME)) }
                                Text(tr(lang, TextKey.LANGUAGE), fontWeight = FontWeight.Bold)
                                var languageMenu by remember { mutableStateOf(false) }
                                Box(Modifier.fillMaxWidth()) {
                                    OutlinedButton(onClick={languageMenu=true},modifier=Modifier.fillMaxWidth(),enabled=!state.busy) {
                                        Text(Languages.active[lang] ?: "English",Modifier.weight(1f))
                                        Text("▾")
                                    }
                                    DropdownMenu(expanded=languageMenu,onDismissRequest={languageMenu=false}) {
                                        Languages.active.forEach { (code,label) ->
                                            DropdownMenuItem(text={Text(label)},onClick={languageMenu=false;vm.setLanguage(code)})
                                        }
                                    }
                                }
                                Text(tr(lang, TextKey.APPEARANCE), fontWeight = FontWeight.Bold)
                                listOf("system" to tr(lang, TextKey.SYSTEM), "light" to tr(lang, TextKey.LIGHT), "dark" to tr(lang, TextKey.DARK)).forEach { (key, text) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = settings.theme == key, onClick = { vm.setTheme(key) })
                                        Text(text)
                                    }
                                }
                                HorizontalDivider()
                                Text(tr(lang, TextKey.AVATAR_STUDIO), fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick=vm::openAvatarStudio,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                    Text(tr(lang, TextKey.EDIT_PERSONAL_APPEARANCE))
                                }
                                var removeAll by rememberSaveable { mutableStateOf(false) }
                                if(settings.appearance!=null) OutlinedButton(onClick=vm::forgetRememberedAvatar,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                    Text(tr(lang, TextKey.FORGET_SAVED_APPEARANCE))
                                }
                                if(settings.appearance!=null || results.any{it.appearanceSnapshot!=null} || state.session?.appearance!=null) {
                                    TextButton(onClick={removeAll=true},enabled=!state.busy){
                                        Text(tr(lang, TextKey.REMOVE_ALL_STORED_PERSONAL_APPEARANCES))
                                    }
                                }
                                if(removeAll) AlertDialog(onDismissRequest={removeAll=false},
                                    title={Text(tr(lang, TextKey.REMOVE_PERSONAL_APPEARANCES))},
                                    text={Text(tr(lang, TextKey.YOUR_SAVED_AVATAR_AND_PERSONALIZED_PORTRAITS_IN_THE_COL))},
                                    confirmButton={TextButton(onClick={removeAll=false;vm.removeAllPersonalPortraits()}){Text(tr(lang, TextKey.REMOVE))}},
                                    dismissButton={TextButton(onClick={removeAll=false}){Text(tr(lang, TextKey.CANCEL))}})
                                if (ads.privacyRequired) OutlinedButton(onClick = ads::privacy) { Text(tr(lang, TextKey.ADVERTISING_PRIVACY)) }
                                BackupControls(vm.catalog, lang)
                                Text("VersoMe ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                                Text(tr(lang, TextKey.DEVELOPMENT_PROTOTYPE_FICTIONAL_ENTERTAINMENT_ONLY), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    }
                }
            }
            if (state.offlineNotice) AlertDialog(
                onDismissRequest = vm::dismissOffline,
                title = { Text(tr(lang, TextKey.INTERNET_CONNECTION_REQUIRED)) },
                text = { Text(tr(lang, if(state.questOfflineNotice) TextKey.QUEST_NEW_INTERNET else TextKey.CONNECT_TO_THE_INTERNET_TO_START_A_NEW_TEST_YOUR_COLLEC)) },
                confirmButton = { TextButton(onClick = vm::retryNetwork) { Text(tr(lang, TextKey.RETRY)) } },
                dismissButton = { Row { TextButton(onClick = vm::dismissOffline) { Text(tr(lang, TextKey.BACK)) }; TextButton(onClick = onExit) { Text(tr(lang, TextKey.EXIT)) } } }
            )
            if (discardDialog) AlertDialog(
                onDismissRequest = { discardDialog = false },
                title = { Text(tr(lang, TextKey.DISCARD_THIS_UNFINISHED_TEST)) },
                confirmButton = { TextButton(onClick = { discardDialog = false; vm.discard() }) { Text(tr(lang, TextKey.DISCARD)) } },
                dismissButton = { TextButton(onClick = { discardDialog = false }) { Text(tr(lang, TextKey.CANCEL)) } }
            )
        }
    }
}

private fun greeting(lang: String, name: String) = if (name.isBlank()) tr(lang, TextKey.HELLO) else tr(lang, TextKey.HELLO_2, name)

@Composable
private fun MenuTile(symbol: String, title: String, modifier: Modifier, enabled: Boolean, click: () -> Unit) {
    Card(onClick = click, enabled = enabled, modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(symbol, fontSize = 33.sp, color = MaterialTheme.colorScheme.primary)
            Text(title, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CharacterCard(c: Character, lang: String, user: String, scene: AvatarScene?) {
    val color = when (c.rarity) { "rare"-> Color(0xFF52E7F2); "epic" -> Color(0xFFE893FF); "legendary" -> Color(0xFFFFC65C); else -> Color(0xFFB8BACB) }
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFF272248), Night)), RoundedCornerShape(24.dp)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("VersoMe", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Portrait(c, Modifier.widthIn(max = 360.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)),scene,900)
        if(scene!=null) Text(tr(lang, TextKey.PERSONAL_AVATAR),color=Color.White,style=MaterialTheme.typography.labelMedium)
        Text(c.name, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text(rarity(lang,c.rarity), color = color, fontWeight = FontWeight.ExtraBold)
        if (user.isNotBlank()) Text(tr(lang, TextKey.ALTERNATE_SELF_OF, user), color = Color.White)
        listOf(
            tr(lang, TextKey.TYPE) to c.type,
            tr(lang, TextKey.ORIGIN) to c.origin,
            tr(lang, TextKey.BIOGRAPHY) to c.biography,
            tr(lang, TextKey.POWER) to c.power,
            tr(lang, TextKey.STRENGTH) to c.strength,
            tr(lang, TextKey.WEAKNESS) to c.weakness,
            tr(lang, TextKey.MISSION) to c.mission
        ).forEach { (label, text) ->
            Column(Modifier.fillMaxWidth()) {
                Text(label, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(text.inLanguage(lang), color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val labels = listOf(tr(lang, TextKey.CURIOSITY),tr(lang, TextKey.COURAGE),tr(lang, TextKey.INGENUITY),
            tr(lang, TextKey.DIPLOMACY),tr(lang, TextKey.INDEPENDENCE),tr(lang, TextKey.CHAOS))
        c.traits.forEachIndexed { index, value ->
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    Text(labels[index], color = Color.White, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    Text("$value%", color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                LinearProgressIndicator(progress = { value / 100f }, color = color, trackColor = Color(0xFF383554), modifier = Modifier.fillMaxWidth())
            }
        }
        Text("vladi.fi", color = Color(0xFFCCC4EB), fontSize = 12.sp)
    }
}


@Composable
internal fun Portrait(character: Character, modifier: Modifier, scene:AvatarScene?=null, avatarSize:Int=600) {
    if(scene!=null) { AvatarImage(scene,modifier,character.name,avatarSize);return }
    val context = LocalContext.current
    val image = remember(context, character.id) {
        runCatching { context.assets.open("portraits/${character.id}.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
    }
    if (image != null) {
        Image(bitmap = image, contentDescription = character.name, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Text(character.symbol, fontSize = 34.sp)
        }
    }
}

@Composable
private fun WorldArt(universe: Universe, modifier: Modifier) {
    val context = LocalContext.current
    val image = remember(context, universe.id) {
        runCatching { context.assets.open("worlds/${universe.id}.webp").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
    }
    if (image != null) {
        Image(image, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(accent(universe.color).copy(alpha=.2f)), contentAlignment = Alignment.Center) {
            Text(universe.symbol, fontSize = 42.sp)
        }
    }
}
