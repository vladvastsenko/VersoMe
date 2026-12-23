package fi.vladi.versome

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import fi.vladi.versome.data.*
import fi.vladi.versome.avatar.Appearance
import fi.vladi.versome.avatar.AvatarScenes
import fi.vladi.versome.game.*
import fi.vladi.versome.quest.QuestEngine
import fi.vladi.versome.quest.AdventureProgress
import fi.vladi.versome.quest.MissionCalendar
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class Page { HOME, UNIVERSES, AVATAR, QUIZ, RESULT, COLLECTION, HISTORY, SETTINGS, COMPARE, ACHIEVEMENTS, ADVENTURES, QUEST, COMIC, BOOK_LIBRARY, BOOK_EDITOR, BOOK_READER, HEROES, HERO_PROFILE, MULTIVERSE_MAP }

data class AvatarDraft(val worldId: String?, val origin: Page, val appearance: Appearance = Appearance(),
    val previewWorldId: String? = null, val previewCharacterId: String? = null)

data class GameState(
    val page: Page = Page.HOME, val session: Session? = null, val result: ResultRow? = null,
    val busy: Boolean = false, val error: String? = null, val offlineNotice: Boolean = false, val freshResult: Boolean = false,
    val avatarDraft: AvatarDraft? = null, val returnPage: Page = Page.HOME,
    val questResultId: String? = null, val questRunId: String? = null, val questOfflineNotice: Boolean = false, val bookDraft:BookDraft? = null, val bookSaved:Boolean = false,
    val bookLibraryFilter:String? = null, val bookLibraryOrigin:Page = Page.HOME,
    val heroResultId:String? = null, val heroOrigin:Page = Page.HOME, val resultOrigin:Page = Page.HOME,
    val adventureOrigin:Page = Page.HOME, val questOrigin:Page = Page.ADVENTURES,
    val mapResultId:String? = null, val mapOrigin:Page = Page.HOME
)

class VersoViewModel(application: Application) : AndroidViewModel(application) {
    val catalog = loadCatalog(application)
    private val prefs = Preferences(application)
    private val db = VersoDatabase.get(application)
    private val dao = db.results()
    private val questDao = db.quests()
    private val bookDao = db.bookDrafts()
    val books = bookDao.observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val questRuns = questDao.observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val internet = Internet(application)
    val settings = prefs.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    val results = dao.observe().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val online = internet.changes().stateIn(viewModelScope, SharingStarted.Eagerly, internet.online())
    private val _state = MutableStateFlow(GameState(busy = true))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val session = prefs.session()
                if (session != null) {
                    val valid = QuizEngine.canResume(catalog, session)
                    if (valid) {
                        if (session.answers.size == session.questionIds.size) {
                            // Keep the durable session visible so a failed result write is retryable.
                            _state.value = GameState(page = Page.QUIZ, session = session, busy = true)
                            finish(session)
                        }
                        else _state.value = GameState(session = session)
                    } else { prefs.saveSession(null); _state.value = GameState() }
                } else _state.value = GameState()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.update { it.copy(busy = false, error = "restore") } }
        }
    }
    fun navigate(page: Page) {
        if (!_state.value.busy) _state.update {
            val parent = when (page) {
                Page.COMPARE, Page.ACHIEVEMENTS, Page.SETTINGS -> if (it.page == page) it.returnPage else it.page
                else -> Page.HOME
            }
            it.copy(page = page, returnPage = parent, error = null, offlineNotice = false, freshResult = false,
                avatarDraft = if(page == Page.AVATAR) it.avatarDraft else null)
        }
    }
    fun back() {
        val current = _state.value
        if(current.busy) return
        if(current.page == Page.AVATAR) { cancelAvatar(); return }
        val parent = when(current.page) {
            Page.COMIC -> Page.QUEST
            Page.QUEST -> current.questOrigin
            Page.BOOK_EDITOR,Page.BOOK_READER -> Page.BOOK_LIBRARY
            Page.BOOK_LIBRARY -> current.bookLibraryOrigin
            Page.RESULT -> current.resultOrigin
            Page.HERO_PROFILE -> current.heroOrigin
            Page.MULTIVERSE_MAP -> current.mapOrigin
            Page.ADVENTURES -> current.adventureOrigin
            Page.COMPARE,Page.ACHIEVEMENTS,Page.SETTINGS -> current.returnPage
            else -> Page.HOME
        }
        _state.update { it.copy(page = parent, returnPage = Page.HOME, freshResult = false, error = null, offlineNotice = false, avatarDraft = null) }
    }
    fun toggleFavorite(characterId: String) = runOperation {
        if (catalog.character(characterId) != null && characterId in dao.unlocked()) prefs.toggleFavorite(characterId)
    }
    fun retryNetwork() { _state.update { it.copy(offlineNotice = !internet.online()) } }
    fun dismissOffline() { _state.update { it.copy(offlineNotice = false, questOfflineNotice = false) } }
    fun start(universeId: String) {
        if (_state.value.busy) return
        if (!internet.online()) { _state.update { it.copy(offlineNotice = true, questOfflineNotice = false) }; return }
        if (_state.value.session != null) { _state.update { it.copy(page = Page.QUIZ) }; return }
        // A fresh test always offers a stock-card path; saved appearance is opt-in per test.
        _state.update { it.copy(page=Page.AVATAR, avatarDraft=AvatarDraft(universeId,it.page),error=null,offlineNotice=false) }
    }
    fun openAvatarStudio() {
        if (_state.value.busy) return
        _state.update { it.copy(page=Page.AVATAR, avatarDraft=AvatarDraft(null,it.page,settings.value.appearance ?: Appearance()),error=null) }
    }
    fun reuseResultAppearance() {
        val current=_state.value
        if(current.busy) return
        val row=current.result ?: return
        val avatar=row.avatarScene() ?: return
        _state.update { it.copy(page=Page.AVATAR,freshResult=false,error=null,avatarDraft=
            AvatarDraft(null,Page.RESULT,avatar.appearance,row.universeId,row.characterId)) }
    }
    fun cancelAvatar() {
        if (_state.value.busy) return
        _state.update { it.copy(page=it.avatarDraft?.origin ?: Page.HOME, avatarDraft=null,error=null,offlineNotice=false) }
    }
    fun editAppearance(value: Appearance) {
        if (!_state.value.busy) _state.update { old ->
            old.copy(avatarDraft=old.avatarDraft?.copy(appearance=value))
        }
    }
    fun continueAvatar(useAppearance: Boolean, remember: Boolean = false) {
        val draft = _state.value.avatarDraft ?: return
        if (_state.value.busy) return
        val world = draft.worldId
        if (world == null) {
            if (!useAppearance) { cancelAvatar(); return }
            runOperation {
                prefs.saveAppearance(draft.appearance)
                _state.update { it.copy(page=draft.origin,avatarDraft=null) }
            }
            return
        }
        // Check the connection again after time spent editing or taking a selfie.
        if (!internet.online()) { _state.update { it.copy(offlineNotice=true,questOfflineNotice=false) }; return }
        if (_state.value.session != null) {
            _state.update { it.copy(page=Page.QUIZ,avatarDraft=null) }
            return
        }
        runOperation {
            val appearance = draft.appearance.takeIf { useAppearance }
            val session = QuizEngine.newSession(catalog, catalog.universe(world)).copy(appearance=appearance)
            prefs.saveSession(session,appearance?.takeIf { remember })
            _state.value = GameState(page = Page.QUIZ, session = session)
        }
    }
    fun forgetRememberedAvatar() = runOperation { prefs.saveAppearance(null) }
    fun removeAllPersonalPortraits() = runOperation {
        val session = prefs.removeAllAppearance()
        _state.update { it.copy(session=session,avatarDraft=null) }
        dao.removeAppearance()
        _state.update { old -> old.copy(result=old.result?.copy(appearanceSnapshot=null)) }
    }
    fun resume() { if (_state.value.session != null) navigate(Page.QUIZ) }
    fun discard() = runOperation { prefs.saveSession(null); _state.value = GameState(page = Page.UNIVERSES) }
    fun random() = start(catalog.universes.random().id)
    fun answer(answerId: String) {
        val current = _state.value.session ?: return
        if (_state.value.busy) return
        runOperation {
            val updated = QuizEngine.append(catalog.universe(current.universeId), current, answerId)
            prefs.saveSession(updated)
            if (updated.answers.size == updated.questionIds.size) { _state.update { it.copy(session = updated) }; finish(updated) }
            else _state.value = GameState(page = Page.QUIZ, session = updated)
        }
    }
    fun previousAnswer() {
        val session = _state.value.session ?: return
        if (session.answers.isEmpty() || session.answers.size == session.questionIds.size) return
        runOperation {
            val edited = QuizEngine.undoLast(session)
            prefs.saveSession(edited)
            _state.value = GameState(page = Page.QUIZ, session = edited)
        }
    }
    fun retryResult() {
        val session = _state.value.session ?: return
        if (session.answers.size == session.questionIds.size) runOperation { finish(session) }
    }
    private suspend fun finish(session: Session) {
        val universe = catalog.universe(session.universeId)
        val existing = dao.byId(session.id)
        val result = existing ?: run {
            val profile = QuizEngine.profile(universe, session)
            val chosen = QuizEngine.match(universe, profile, dao.unlocked().toSet())
            ResultRow(session.id, universe.id, chosen.id, profile.joinToString(","), System.currentTimeMillis(), catalog.version,
                session.appearance?.let { AvatarScenes.encode(AvatarScenes.create(universe.id,chosen.id,it)) })
                .also { dao.insert(it) }
        }
        prefs.saveSession(null)
        _state.value = GameState(page = Page.RESULT, result = result, freshResult = true)
    }
    fun showResult(result: ResultRow) {
        if (!_state.value.busy) _state.update {
            it.copy(page=Page.RESULT,result=result,freshResult=false,
                resultOrigin=it.page.takeIf{page->page in setOf(Page.COLLECTION,Page.HISTORY,Page.HERO_PROFILE)}?:Page.HOME)
        }
    }
    fun openHero(resultId:String) = runOperation {
        val result=dao.byId(resultId) ?: return@runOperation
        if(catalog.character(result.characterId)==null)return@runOperation
        _state.update{
            val origin=when(it.page){
                Page.RESULT -> if(it.resultOrigin==Page.HERO_PROFILE)it.heroOrigin else it.resultOrigin
                Page.ADVENTURES -> if(it.adventureOrigin==Page.HERO_PROFILE)it.heroOrigin else Page.ADVENTURES
                Page.HERO_PROFILE -> it.heroOrigin
                Page.HEROES,Page.COLLECTION,Page.HISTORY -> it.page
                else -> Page.HOME
            }
            it.copy(page=Page.HERO_PROFILE,heroResultId=result.id,heroOrigin=origin,freshResult=false,error=null,offlineNotice=false)
        }
    }
    fun openMap(resultId:String?=null) {
        if(_state.value.busy)return
        _state.update{
            val origin=when(it.page){
                Page.HERO_PROFILE -> Page.HERO_PROFILE
                Page.ADVENTURES -> if(it.adventureOrigin==Page.MULTIVERSE_MAP)it.mapOrigin else Page.ADVENTURES
                Page.MULTIVERSE_MAP -> it.mapOrigin
                else -> Page.HOME
            }
            it.copy(page=Page.MULTIVERSE_MAP,mapResultId=resultId,mapOrigin=origin,error=null,offlineNotice=false,freshResult=false)
        }
    }
    fun selectMapHero(id:String) {
        if(!_state.value.busy && _state.value.page==Page.MULTIVERSE_MAP)
            _state.update{it.copy(mapResultId=id)}
    }
    fun openAdventures(resultId: String? = null) {
        if (_state.value.busy) return
        _state.update {
            val origin=when(it.page){
                Page.HERO_PROFILE -> Page.HERO_PROFILE
                Page.QUEST,Page.COMIC -> if(it.questOrigin in setOf(Page.HERO_PROFILE,Page.MULTIVERSE_MAP))it.questOrigin else it.adventureOrigin
                Page.ADVENTURES -> it.adventureOrigin
                else -> Page.HOME
            }
            it.copy(page=Page.ADVENTURES,questResultId=resultId,questRunId=null,
                adventureOrigin=origin,mapOrigin=if(origin==Page.MULTIVERSE_MAP && it.mapOrigin==Page.ADVENTURES)Page.HOME else it.mapOrigin,heroOrigin=if(origin==Page.HERO_PROFILE && it.heroOrigin==Page.ADVENTURES)Page.HOME else it.heroOrigin,
                freshResult=false,error=null,offlineNotice=false)
        }
    }
    fun openBookLibrary(resultId:String?=null) {
        if(_state.value.busy)return
        _state.update{it.copy(page=Page.BOOK_LIBRARY,bookLibraryFilter=resultId,
            bookLibraryOrigin=it.page.takeIf{page->page in setOf(Page.ADVENTURES,Page.HERO_PROFILE)}?:Page.HOME,
            bookDraft=null,bookSaved=false,error=null,offlineNotice=false,freshResult=false)}
    }
    fun showAllBooks() {
        if(!_state.value.busy && _state.value.page==Page.BOOK_LIBRARY)_state.update{it.copy(bookLibraryFilter=null)}
    }
    fun newBook(resultId:String) = runOperation {
        if(_state.value.page!=Page.BOOK_LIBRARY)return@runOperation
        val result=dao.byId(resultId) ?: return@runOperation
        val draft=BookDraft.initial(result,questDao.snapshot()).asNewEdition()
        _state.update{it.copy(page=Page.BOOK_EDITOR,bookDraft=draft,bookSaved=false,error=null)}
    }
    fun newCampaignBook(resultId:String) = runOperation {
        if(_state.value.page!=Page.ADVENTURES)return@runOperation
        val result=dao.byId(resultId) ?: return@runOperation
        val draft=BookDraft.campaignInitial(result,questDao.snapshot(),tr(settings.value.language,TextKey.CAMPAIGN_TITLE)).asNewEdition()
        if(draft.ids().isEmpty())return@runOperation
        _state.update{it.copy(page=Page.BOOK_EDITOR,bookLibraryFilter=resultId,bookLibraryOrigin=Page.ADVENTURES,
            bookDraft=draft,bookSaved=false,error=null)}
    }
    fun editBook(bookId:String) = openSavedBook(bookId,Page.BOOK_EDITOR)
    fun readBook(bookId:String) = openSavedBook(bookId,Page.BOOK_READER)
    private fun openSavedBook(bookId:String,page:Page) = runOperation {
        val stored=bookDao.byId(bookId) ?: return@runOperation
        val result=dao.byId(stored.resultId) ?: return@runOperation
        val draft=stored.reconcile(result,questDao.snapshot())
        _state.update{it.copy(page=page,bookDraft=draft,bookSaved=stored==draft,error=null)}
    }
    fun copyBook(bookId:String) = runOperation {
        if(_state.value.page!=Page.BOOK_LIBRARY)return@runOperation
        val stored=bookDao.byId(bookId) ?: return@runOperation
        val result=dao.byId(stored.resultId) ?: return@runOperation
        val draft=stored.reconcile(result,questDao.snapshot()).asNewEdition()
        _state.update{it.copy(page=Page.BOOK_EDITOR,bookDraft=draft,bookSaved=false,error=null)}
    }
    fun saveBookDraft(draft:BookDraft) = runOperation {
        val current=_state.value
        val active=current.bookDraft ?: return@runOperation
        if(current.page!=Page.BOOK_EDITOR || active.bookId!=draft.bookId ||
            active.resultId!=draft.resultId)return@runOperation
        val updated=draft.copy(updatedAt=System.currentTimeMillis())
        db.withTransaction {
            val result=checkNotNull(dao.byId(draft.resultId))
            require(updated.validFor(result,questDao.snapshot()))
            val existing=bookDao.byId(draft.bookId)
            require(existing==null || existing.resultId==draft.resultId)
            bookDao.save(updated)
        }
        _state.update{it.copy(bookDraft=updated,bookSaved=true)}
    }
    fun deleteBook(bookId:String) = runOperation {
        if(_state.value.page==Page.BOOK_LIBRARY)bookDao.delete(bookId)
    }
    fun selectQuestHero(id: String) {
        if (!_state.value.busy) _state.update { it.copy(questResultId=id) }
    }
    fun startQuest(resultId: String, questId: String) {
        if (_state.value.busy || QuestEngine.definition(questId) == null) return
        if (!internet.online()) { _state.update { it.copy(offlineNotice=true, questOfflineNotice=true) }; return }
        runOperation {
            val result = dao.byId(resultId) ?: return@runOperation
            if (catalog.character(result.characterId) == null) return@runOperation
            // Revalidate against durable choices before opening a locked bonus adventure.
            if(!AdventureProgress.canStart(questId,AdventureProgress.forResult(result,questDao.snapshot()),result.universeId)) return@runOperation
            val run = QuestRun(UUID.randomUUID().toString(),result.id,result.characterId,questId,createdAt=System.currentTimeMillis())
            check(questDao.insert(run) != -1L)
            _state.update { it.copy(page=Page.QUEST,questRunId=run.id,questResultId=resultId,mapResultId=if(it.page==Page.MULTIVERSE_MAP)resultId else it.mapResultId,questOrigin=if(it.page in setOf(Page.HERO_PROFILE,Page.MULTIVERSE_MAP))it.page else Page.ADVENTURES, freshResult=false,offlineNotice=false) }
        }
    }
    fun openQuest(id: String) = runOperation {
        val run = questDao.byId(id) ?: return@runOperation
        val result = dao.byId(run.resultId) ?: return@runOperation
        require(run.belongsTo(result))
        _state.update { it.copy(page=Page.QUEST,questRunId=id,questResultId=result.id,mapResultId=if(it.page==Page.MULTIVERSE_MAP)result.id else it.mapResultId,questOrigin=if(it.page in setOf(Page.HERO_PROFILE,Page.MULTIVERSE_MAP))it.page else Page.ADVENTURES, error=null, freshResult=false) }
    }
    fun chooseQuest(id: String, expected: String, choice: String) = runOperation {
        val run = questDao.byId(id) ?: return@runOperation
        if(run.path != expected || _state.value.questRunId != id || _state.value.page != Page.QUEST) return@runOperation
        val definition = QuestEngine.definition(run.questId) ?: error("Unknown quest")
        val result=dao.byId(run.resultId) ?: return@runOperation
        require(run.belongsTo(result))
        val rewards=AdventureProgress.forResult(result,questDao.snapshot()).rewards
        val next = QuestEngine.advanceWithRewards(definition,run.path,choice,rewards)
        val stamp=if(QuestEngine.complete(definition,next)) MissionCalendar.finishStamp(run.createdAt,System.currentTimeMillis(),java.time.ZoneId.systemDefault()) else null
        check(questDao.advance(id,expected,next,stamp?.time,stamp?.day)==1)
    }
    fun showComic() = runOperation {
        val id = _state.value.questRunId ?: return@runOperation
        val run = questDao.byId(id) ?: return@runOperation
        val quest = QuestEngine.definition(run.questId) ?: return@runOperation
        if (QuestEngine.complete(quest,run.path)) _state.update { it.copy(page=Page.COMIC) }
    }
    fun deleteQuest(id: String) = runOperation {
        val removed=db.withTransaction {
            if(bookDao.references(id)>0)false else {questDao.delete(id);true}
        }
        if(!removed){_state.update{it.copy(error="book_reference")};return@runOperation}
        if (_state.value.questRunId == id) _state.update { it.copy(page=Page.ADVENTURES,questRunId=null) }
    }
    fun setName(name: String) { viewModelScope.launch { prefs.name(name) } }
    fun setLanguage(language: String) { viewModelScope.launch { prefs.language(language) } }
    fun setTheme(theme: String) { viewModelScope.launch { prefs.theme(theme) } }
    private fun runOperation(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.update { it.copy(error = "storage", busy = false) } }
            finally { _state.update { it.copy(busy = false) } }
        }
    }
}
