package com.trophytracker.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.trophytracker.app.container
import com.trophytracker.app.data.DemoData
import com.trophytracker.app.data.NowPlayingResolver
import com.trophytracker.app.data.SyncStatus
import com.trophytracker.app.data.ThemeMode
import com.trophytracker.app.stats.StatsEngine
import com.trophytracker.app.stats.StatsRange
import com.trophytracker.app.stats.StatsReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

sealed interface LoginState {
    data object Idle : LoginState
    data object Working : LoginState
    data class Error(val message: String) : LoginState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val container = app.container
    private val repo = container.repository
    private val settings = container.settings
    private val session = container.session

    val snapshot = repo.snapshot
    val earnings = repo.earnings
    val status = repo.status
    val signedIn = session.signedIn
    val theme = settings.theme
    val revealHidden = settings.revealHidden
    val pinnedGame = settings.pinnedGame
    val backgroundSync = settings.backgroundSync
    /** Trophy names and icons loaded so far, by game id. */
    val definitions = repo.definitions

    private val _login = MutableStateFlow<LoginState>(LoginState.Idle)
    val login: StateFlow<LoginState> = _login.asStateFlow()

    /** Shows the sign-in screen over cached data, e.g. after the session expired. */
    private val _reauth = MutableStateFlow(false)
    val reauth: StateFlow<Boolean> = _reauth.asStateFlow()

    private val _range = MutableStateFlow(StatsRange.MONTHS_12)
    val range: StateFlow<StatsRange> = _range.asStateFlow()

    val stats: StateFlow<StatsReport?> = combine(snapshot, earnings, _range) { snap, earned, range -> Triple(snap, earned, range) }
        .mapLatest { (snap, earned, range) ->
            snap ?: return@mapLatest null
            StatsEngine.compute(
                summary = snap.summary,
                titles = snap.titles,
                earnings = earned,
                played = snap.played,
                range = range,
                now = System.currentTimeMillis(),
                zone = ZoneId.systemDefault(),
                playedGameIdFor = { NowPlayingResolver.gameIdFor(it, snap.titles, snap.titleIdMap) },
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            repo.loadCache()
            val snap = repo.snapshot.value
            if (session.signedIn.value && snap != null && !snap.isDemo &&
                System.currentTimeMillis() - snap.syncedAt > AUTO_REFRESH_AFTER_MS
            ) {
                repo.sync()
            }
        }
    }

    fun setRange(range: StatsRange) {
        _range.value = range
    }

    fun refresh(includeHistory: Boolean = true) {
        viewModelScope.launch { repo.sync(includeHistory) }
    }

    fun fullResync() {
        viewModelScope.launch { repo.resyncAll() }
    }

    fun signInWithCode(code: String) = signIn { session.signInWithCode(code) }

    fun signInWithNpsso(npsso: String) = signIn { session.signInWithNpsso(npsso) }

    private fun signIn(block: suspend () -> Unit) {
        if (_login.value == LoginState.Working) return
        _login.value = LoginState.Working
        viewModelScope.launch {
            try {
                block()
                if (repo.snapshot.value?.isDemo == true) repo.clear()
                _login.value = LoginState.Idle
                _reauth.value = false
                repo.clearError()
                repo.sync()
            } catch (e: Exception) {
                _login.value = LoginState.Error(e.message ?: "Sign-in failed. Please try again.")
            }
        }
    }

    fun loginError(message: String) {
        _login.value = LoginState.Error(message)
    }

    fun clearLoginError() {
        if (_login.value is LoginState.Error) _login.value = LoginState.Idle
    }

    fun startDemo() {
        viewModelScope.launch {
            val bundle = withContext(Dispatchers.Default) { DemoData.generate(System.currentTimeMillis()) }
            repo.install(bundle)
            _reauth.value = false
        }
    }

    fun requestSignIn() {
        _reauth.value = true
    }

    fun cancelSignIn() {
        _reauth.value = false
        clearLoginError()
    }

    fun signOut() {
        viewModelScope.launch {
            session.signOut()
            settings.setPinnedGame(null)
            repo.clear()
            _reauth.value = false
        }
    }

    fun setPinned(gameId: String?) {
        settings.setPinnedGame(gameId)
        viewModelScope.launch { repo.repickNowPlaying() }
    }

    fun setTheme(mode: ThemeMode) = settings.setTheme(mode)
    fun setRevealHidden(value: Boolean) = settings.setRevealHidden(value)
    fun setBackgroundSync(value: Boolean) = settings.setBackgroundSync(value)

    fun dismissError() = repo.clearError()

    /** Fresh trophy state and names for a game screen. */
    fun openGame(gameId: String) {
        viewModelScope.launch { repo.refreshGame(gameId) }
    }

    /** Makes sure a game's trophy names are loaded (from disk or PSN); they arrive via [definitions]. */
    fun loadDefinitions(gameId: String) {
        viewModelScope.launch { runCatching { repo.definitions(gameId) } }
    }

    /** Loads names for trophies shown in lists that span many games (recent, rarest, easiest). */
    fun ensureNames(gameIds: Collection<String>) {
        if (gameIds.isEmpty()) return
        viewModelScope.launch { repo.ensureDefinitions(gameIds.take(12)) }
    }

    val syncing: StateFlow<Boolean> = status.map { it is SyncStatus.Running }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private companion object {
        const val AUTO_REFRESH_AFTER_MS = 10 * 60 * 1000L
    }
}
