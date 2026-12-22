package fi.vladi.versome

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fi.vladi.versome.data.*
import fi.vladi.versome.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class Page { HOME, UNIVERSES, QUIZ, RESULT, COLLECTION, HISTORY, SETTINGS, COMPARE, ACHIEVEMENTS }

data class GameState(
    val page: Page = Page.HOME, val session: Session? = null, val result: ResultRow? = null,
    val busy: Boolean = false, val error: String? = null, val offlineNotice: Boolean = false, val freshResult: Boolean = false
)

class VersoViewModel(application: Application) : AndroidViewModel(application) {
    val catalog = loadCatalog(application)
    private val prefs = Preferences(application)
    private val dao = VersoDatabase.get(application).results()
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
                    val valid = session.catalogVersion == catalog.version &&
                        catalog.universes.any { it.id == session.universeId }
                    if (valid) {
                        if (session.answers.size == session.questionIds.size) finish(session)
                        else _state.value = GameState(session = session)
                    } else { prefs.saveSession(null); _state.value = GameState() }
                } else _state.value = GameState()
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.value = GameState(error = "restore") }
        }
    }
    fun navigate(page: Page) {
        if (!_state.value.busy) _state.update { it.copy(page = page, error = null, offlineNotice = false, freshResult = false) }
    }
    fun retryNetwork() { _state.update { it.copy(offlineNotice = !internet.online()) } }
    fun dismissOffline() { _state.update { it.copy(offlineNotice = false) } }
    fun start(universeId: String) {
        if (_state.value.busy) return
        if (!internet.online()) { _state.update { it.copy(offlineNotice = true) }; return }
        if (_state.value.session != null) { _state.update { it.copy(page = Page.QUIZ) }; return }
        runOperation {
            val session = QuizEngine.newSession(catalog, catalog.universe(universeId))
            prefs.saveSession(session)
            _state.value = GameState(page = Page.QUIZ, session = session)
        }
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
            ResultRow(session.id, universe.id, chosen.id, profile.joinToString(","), System.currentTimeMillis(), catalog.version)
                .also { dao.insert(it) }
        }
        prefs.saveSession(null)
        _state.value = GameState(page = Page.RESULT, result = result, freshResult = true)
    }
    fun showResult(result: ResultRow) {
        if (!_state.value.busy) _state.update { it.copy(page = Page.RESULT, result = result, freshResult = false) }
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
