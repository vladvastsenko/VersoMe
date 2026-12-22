package fi.vladi.versome.ui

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
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.time.LocalDate

private val Night = Color(0xFF111127)
private val Violet = Color(0xFF8055E7)
private val Cyan = Color(0xFF52E7F2)
private val dark = darkColorScheme(primary = Color(0xFFC4AEFF), secondary = Cyan, background = Night,
    surface = Color(0xFF1F1E38), surfaceVariant = Color(0xFF2C2949), onBackground = Color(0xFFF6F4FF))
private val light = lightColorScheme(primary = Color(0xFF6543BD), secondary = Color(0xFF006B75),
    background = Color(0xFFF8F5FF), surface = Color.White, surfaceVariant = Color(0xFFEDE7FA))
private fun accent(value: String) = runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrDefault(Violet)
internal fun tr(lang: String, en: String, ru: String) = if (lang == "ru") ru else en
internal fun rarity(lang: String, value: String): String = when (value) {
    "rare" -> tr(lang, "Rare", "Редкий")
    "epic" -> tr(lang, "Epic", "Эпический")
    "legendary" -> tr(lang, "Legendary", "Легендарный")
    else -> tr(lang, "Common", "Обычный")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersoApp(vm: VersoViewModel, ads: Ads, onExit: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val lang = settings.language
    var splash by remember { mutableStateOf(true) }
    var discardDialog by remember { mutableStateOf(false) }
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
                    Text("Discover your other selves.", color = Cyan)
                    Text(greeting(lang, settings.name), color = Color.White)
                }
            }
        } else {
            fun goHome() {
                if(state.page == Page.AVATAR) { vm.cancelAvatar(); return }
                val new = state.page == Page.RESULT && state.freshResult
                vm.navigate(Page.HOME)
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
                                    Triple(Page.HOME, "⌂", tr(lang,"Home","Главная")),
                                    Triple(Page.UNIVERSES,"✦",tr(lang,"Worlds","Вселенные")),
                                    Triple(Page.COLLECTION,"▧",tr(lang,"Collection","Коллекция")),
                                    Triple(Page.HISTORY,"◷",tr(lang,"History","История"))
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
                    LaunchedEffect(state.page, state.session?.answers?.size) { scroll.scrollTo(0) }
                    Column(Modifier.widthIn(max = 880.dp).fillMaxWidth().verticalScroll(scroll).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (!online && state.page != Page.QUIZ && state.page != Page.RESULT) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(tr(lang,"Internet required for new tests. Saved cards remain available.","Для новых тестов нужен интернет. Сохранённые карточки доступны."), Modifier.weight(1f))
                                    TextButton(onClick = vm::retryNetwork) { Text(tr(lang,"Retry","Повторить")) }
                                }
                            }
                        }
                        if (state.error != null) Text(tr(lang, "Could not save or restore the test. Please try again.", "Не удалось сохранить или восстановить тест. Попробуйте снова."), color = MaterialTheme.colorScheme.error)
                        when (state.page) {
                            Page.HOME -> {
                                Text(greeting(lang, settings.name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF402677), Color(0xFF225D81))), RoundedCornerShape(24.dp)).padding(24.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(tr(lang,"Who are you in another universe?","Кто ты в другой вселенной?"), fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                                        Text("Discover your other selves.", color = Color(0xFFDCE0FF))
                                        Button(onClick = { vm.navigate(Page.UNIVERSES) }, enabled = !state.busy) { Text(tr(lang,"Choose a universe","Выбрать вселенную")) }
                                    }
                                }
                                if (state.session != null) {
                                    Button(onClick = vm::resume, modifier = Modifier.fillMaxWidth(), enabled = !state.busy) { Text(tr(lang,"Resume test","Продолжить тест")) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MenuTile("✧", tr(lang,"Random test","Случайный тест"), Modifier.weight(1f), !state.busy, vm::random)
                                    MenuTile("▧", tr(lang,"My collection","Моя коллекция"), Modifier.weight(1f), !state.busy) { vm.navigate(Page.COLLECTION) }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MenuTile("◈", tr(lang,"Compare characters","Сравнить персонажей"), Modifier.weight(1f), !state.busy) { vm.navigate(Page.COMPARE) }
                                    MenuTile("🏆", tr(lang,"Achievements","Достижения"), Modifier.weight(1f), !state.busy) { vm.navigate(Page.ACHIEVEMENTS) }
                                }
                                Card(onClick = vm::openAvatarStudio, enabled = !state.busy,
                                    colors = CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                        Text("✧",fontSize=34.sp)
                                        Column(Modifier.weight(1f)){Text("Avatar Studio",fontWeight=FontWeight.Bold);Text(tr(lang,"Create or edit your appearance","Создай или измени внешность"),style=MaterialTheme.typography.bodyMedium)}
                                        Text("›",fontSize=26.sp)
                                    }
                                }
                                CollectionFeatures.daily(vm.catalog,LocalDate.now())?.let { daily ->
                                    DailyCard(daily, lang, !state.busy && state.session == null) { vm.start(daily.universe.id) }
                                }
                                val total = vm.catalog.universes.sumOf { it.characters.size }
                                val collected = results.map { it.characterId }.distinct().size
                                Text(tr(lang, "Collection: $collected / $total", "Коллекция: $collected / $total"), fontWeight = FontWeight.Bold)
                                LinearProgressIndicator(progress = { collected.toFloat() / total.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                                Text(tr(lang,"Fictional entertainment only. Not a psychological test.","Только развлечение. Не психологический тест."), style = MaterialTheme.typography.bodySmall)
                            }
                            Page.UNIVERSES -> {
                                Text(tr(lang,"Choose your universe","Выбери свою вселенную"), style = MaterialTheme.typography.headlineSmall)
                                if (state.session != null) {
                                    Button(onClick = vm::resume, enabled = !state.busy) { Text(tr(lang,"Resume current test","Продолжить текущий тест")) }
                                    OutlinedButton(onClick = { discardDialog = true }, enabled = !state.busy) { Text(tr(lang,"Discard unfinished test","Удалить незавершённый тест")) }
                                }
                                vm.catalog.universes.forEach { u ->
                                    Card(onClick = { vm.start(u.id) }, enabled = !state.busy,
                                        colors = CardDefaults.cardColors(containerColor = accent(u.color).copy(alpha = 0.18f))) {
                                        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                            WorldArt(u, Modifier.size(82.dp).clip(RoundedCornerShape(14.dp)))
                                            Column(Modifier.weight(1f)) {
                                                Text(u.title.inLanguage(lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                                Text(tr(lang,"${u.characters.size} characters","Персонажей: ${u.characters.size}"))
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
                                        Text(tr(lang,"Question ${index+1} of ${questions.size}","Вопрос ${index+1} из ${questions.size}"))
                                        LinearProgressIndicator(progress = { index.toFloat() / questions.size }, modifier = Modifier.fillMaxWidth())
                                        Text(q.text.inLanguage(lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        QuizEngine.displayedAnswers(q, session).forEach { answer ->
                                            OutlinedCard(onClick = { vm.answer(answer.id) }, enabled = !state.busy) {
                                                Text(answer.text.inLanguage(lang), Modifier.fillMaxWidth().padding(20.dp), style = MaterialTheme.typography.bodyLarge)
                                            }
                                        }
                                        if (!online) Text(tr(lang,"Connection lost. You can finish this saved test.","Связь потеряна. Можно закончить этот тест."), style = MaterialTheme.typography.bodySmall)
                                    } else if (!state.busy) {
                                        Text(tr(lang,"Your answers are saved.","Ответы сохранены."))
                                        Button(onClick = vm::retryResult) { Text(tr(lang,"Retry result","Повторить получение результата")) }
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
                                            CharacterCard(character, lang, settings.name, result.avatarScene())
                                            CardExportControls(character, lang, settings.name, result.avatarScene())
                                            if(result.avatarScene()!=null) OutlinedButton(onClick=vm::reuseResultAppearance,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                                Text(tr(lang,"Reuse this appearance","Использовать эту внешность снова"))
                                            }
                                        }
                                    }
                                    if (!revealed) {
                                        Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                    Button(onClick = { goHome() }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text(tr(lang,"Back to home","На главную")) }
                                    Text(tr(lang,"Saved automatically. All statistics are fictional.","Сохранено автоматически. Все характеристики вымышлены."), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Page.COLLECTION, Page.HISTORY -> {
                                val collection = state.page == Page.COLLECTION
                                Text(if (collection) tr(lang,"My collection","Моя коллекция") else tr(lang,"Test history","История тестов"), style = MaterialTheme.typography.headlineSmall)
                                if (collection) {
                                    ProgressSummary(vm.catalog, results, lang)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { vm.navigate(Page.COMPARE) }, modifier = Modifier.weight(1f), enabled = !state.busy) { Text(tr(lang,"Compare","Сравнить")) }
                                        OutlinedButton(onClick = { vm.navigate(Page.ACHIEVEMENTS) }, modifier = Modifier.weight(1f), enabled = !state.busy) { Text(tr(lang,"Achievements","Достижения")) }
                                    }
                                }
                                val all = if (collection) results.distinctBy { it.characterId } else results
                                var historyPage by rememberSaveable { mutableIntStateOf(0) }
                                val pageCount = ((all.size + 49)/50).coerceAtLeast(1)
                                val currentPage = historyPage.coerceIn(0,pageCount-1)
                                val shown = if (collection) all else all.drop(currentPage*50).take(50)
                                if (shown.isEmpty()) Text(tr(lang,"Complete your first test to get a card.","Пройди первый тест, чтобы получить карточку."))
                                if (!collection && pageCount > 1) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        TextButton(onClick = { historyPage = currentPage-1 }, enabled = currentPage > 0) { Text(tr(lang,"Previous","Назад")) }
                                        Text("${currentPage+1} / $pageCount")
                                        TextButton(onClick = { historyPage = currentPage+1 }, enabled = currentPage+1 < pageCount) { Text(tr(lang,"Next","Далее")) }
                                    }
                                }
                                shown.forEach { row ->
                                    vm.catalog.character(row.characterId)?.let { c ->
                                        Card(onClick = { vm.showResult(row) }) {
                                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Portrait(c, Modifier.size(66.dp).clip(RoundedCornerShape(10.dp)), row.avatarScene(),192)
                                                Column(Modifier.weight(1f)) {
                                                    Text(c.name, fontWeight = FontWeight.Bold)
                                                    Text(rarity(lang, c.rarity))
                                                    if(row.avatarScene()!=null) Text(tr(lang,"Personal avatar","Персональный аватар"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)
                                                    if (!collection) Text(DateFormat.getDateTimeInstance().format(Date(row.createdAt)), style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Page.COMPARE -> CompareScreen(vm.catalog, results, lang)
                            Page.ACHIEVEMENTS -> AchievementsScreen(vm.catalog, results, lang)
                            Page.SETTINGS -> {
                                Text(tr(lang,"Settings","Настройки"), style = MaterialTheme.typography.headlineSmall)
                                var name by remember(settings.name) { mutableStateOf(settings.name) }
                                OutlinedTextField(name, { name = it.take(40) }, label = { Text(tr(lang,"Name","Имя")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Button(onClick = { vm.setName(name) }) { Text(tr(lang,"Save name","Сохранить имя")) }
                                Text(tr(lang,"Language","Язык"), fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = lang == "en", onClick = { vm.setLanguage("en") }, label = { Text("English") })
                                    FilterChip(selected = lang == "ru", onClick = { vm.setLanguage("ru") }, label = { Text("Русский") })
                                }
                                Text(tr(lang,"Appearance","Оформление"), fontWeight = FontWeight.Bold)
                                listOf("system" to tr(lang,"System","Системное"), "light" to tr(lang,"Light","Светлое"), "dark" to tr(lang,"Dark","Тёмное")).forEach { (key, text) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RadioButton(selected = settings.theme == key, onClick = { vm.setTheme(key) })
                                        Text(text)
                                    }
                                }
                                HorizontalDivider()
                                Text("Avatar Studio", fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick=vm::openAvatarStudio,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                    Text(tr(lang,"Edit personal appearance","Редактировать личную внешность"))
                                }
                                var removeAll by rememberSaveable { mutableStateOf(false) }
                                if(settings.appearance!=null) OutlinedButton(onClick=vm::forgetRememberedAvatar,enabled=!state.busy,modifier=Modifier.fillMaxWidth()){
                                    Text(tr(lang,"Forget saved appearance","Забыть сохранённую внешность"))
                                }
                                if(settings.appearance!=null || results.any{it.appearanceSnapshot!=null} || state.session?.appearance!=null) {
                                    TextButton(onClick={removeAll=true},enabled=!state.busy){
                                        Text(tr(lang,"Remove all stored personal appearances","Удалить все сохранённые параметры внешности"))
                                    }
                                }
                                if(removeAll) AlertDialog(onDismissRequest={removeAll=false},
                                    title={Text(tr(lang,"Remove personal appearances?","Удалить персональные параметры?"))},
                                    text={Text(tr(lang,"Your saved avatar and personalized portraits in the collection and current test will revert to the original illustrations. Quiz results remain. Files you previously exported are not changed.","Личный аватар и персональные портреты в коллекции и текущем тесте заменятся обычными иллюстрациями. Результаты тестов сохранятся. Ранее экспортированные файлы не изменятся."))},
                                    confirmButton={TextButton(onClick={removeAll=false;vm.removeAllPersonalPortraits()}){Text(tr(lang,"Remove","Удалить"))}},
                                    dismissButton={TextButton(onClick={removeAll=false}){Text(tr(lang,"Cancel","Отмена"))}})
                                if (ads.privacyRequired) OutlinedButton(onClick = ads::privacy) { Text(tr(lang,"Advertising privacy","Конфиденциальность рекламы")) }
                                BackupControls(vm.catalog, lang)
                                Text("VersoMe ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                                Text(tr(lang,"Development prototype · Fictional entertainment only", "Тестовая версия · Только развлечение"), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    }
                }
            }
            if (state.offlineNotice) AlertDialog(
                onDismissRequest = vm::dismissOffline,
                title = { Text(tr(lang,"Internet connection required","Нужен интернет")) },
                text = { Text(tr(lang,"Connect to the internet to start a new test. Your collection is safe.","Подключитесь к интернету, чтобы начать новый тест. Коллекция в безопасности.")) },
                confirmButton = { TextButton(onClick = vm::retryNetwork) { Text(tr(lang,"Retry","Повторить")) } },
                dismissButton = { Row { TextButton(onClick = vm::dismissOffline) { Text(tr(lang,"Back","Назад")) }; TextButton(onClick = onExit) { Text(tr(lang,"Exit","Выход")) } } }
            )
            if (discardDialog) AlertDialog(
                onDismissRequest = { discardDialog = false },
                title = { Text(tr(lang,"Discard this unfinished test?","Удалить этот незавершённый тест?")) },
                confirmButton = { TextButton(onClick = { discardDialog = false; vm.discard() }) { Text(tr(lang,"Discard","Удалить")) } },
                dismissButton = { TextButton(onClick = { discardDialog = false }) { Text(tr(lang,"Cancel","Отмена")) } }
            )
        }
    }
}

private fun greeting(lang: String, name: String) = if (name.isBlank()) tr(lang,"Hello!","Привет!") else tr(lang,"Hello, $name!","Привет, $name!")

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
        if(scene!=null) Text(tr(lang,"Personal avatar","Персональный аватар"),color=Color.White,style=MaterialTheme.typography.labelMedium)
        Text(c.name, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text(rarity(lang,c.rarity), color = color, fontWeight = FontWeight.ExtraBold)
        if (user.isNotBlank()) Text(tr(lang,"Alternate self of $user","Альтернативное я: $user"), color = Color.White)
        listOf(
            tr(lang,"Type","Тип") to c.type,
            tr(lang,"Origin","Происхождение") to c.origin,
            tr(lang,"Biography","Биография") to c.biography,
            tr(lang,"Power","Суперспособность") to c.power,
            tr(lang,"Strength","Сильная сторона") to c.strength,
            tr(lang,"Weakness","Слабая сторона") to c.weakness,
            tr(lang,"Mission","Миссия") to c.mission
        ).forEach { (label, text) ->
            Column(Modifier.fillMaxWidth()) {
                Text(label, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                Text(text.inLanguage(lang), color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
        val labels = listOf(tr(lang,"Curiosity","Любопытство"),tr(lang,"Courage","Смелость"),tr(lang,"Ingenuity","Изобретательность"),
            tr(lang,"Diplomacy","Дипломатичность"),tr(lang,"Independence","Независимость"),tr(lang,"Chaos","Хаос"))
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
