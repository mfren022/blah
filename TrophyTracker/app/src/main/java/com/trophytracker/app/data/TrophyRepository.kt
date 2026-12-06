package com.trophytracker.app.data

import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.NowPlaying
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.PlayedGame
import com.trophytracker.app.data.model.Presence
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.psn.PsnApi
import com.trophytracker.app.data.psn.PsnApiException
import com.trophytracker.app.data.psn.PsnAuthException
import com.trophytracker.app.data.psn.RateLimitedException
import com.trophytracker.app.data.psn.SessionExpiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Running(val message: String, val done: Int = 0, val total: Int = 0) : SyncStatus
    data class Failed(val message: String, val sessionExpired: Boolean = false) : SyncStatus
}

class TrophyRepository(
    private val api: PsnApi,
    private val store: LocalStore,
    /** The game the user pinned as "current", if any. */
    private val pinnedGame: () -> String?,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _snapshot = MutableStateFlow<Snapshot?>(null)
    val snapshot: StateFlow<Snapshot?> = _snapshot.asStateFlow()

    private val _earnings = MutableStateFlow<Map<String, TitleTrophies>>(emptyMap())
    val earnings: StateFlow<Map<String, TitleTrophies>> = _earnings.asStateFlow()

    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    /** Trophy names/icons loaded so far, by game id. Filled lazily from disk or the network. */
    private val _definitions = MutableStateFlow<Map<String, TitleDefinitions>>(emptyMap())
    val definitions: StateFlow<Map<String, TitleDefinitions>> = _definitions.asStateFlow()
    private val defsMutex = Mutex()
    private val syncMutex = Mutex()
    private val earningsMutex = Mutex()

    suspend fun loadCache() = withContext(Dispatchers.IO) {
        if (_snapshot.value == null) _snapshot.value = store.loadSnapshot()
        if (_earnings.value.isEmpty()) _earnings.value = store.loadEarnings()
    }

    /** Replaces everything with a self-contained data set (demo mode). */
    suspend fun install(bundle: DataBundle) = withContext(Dispatchers.IO) {
        store.clear()
        bundle.definitions.forEach { store.saveDefinitions(it) }
        store.saveEarnings(bundle.earnings)
        store.saveSnapshot(bundle.snapshot)
        _definitions.value = bundle.definitions.associateBy { it.titleId }
        _earnings.value = bundle.earnings
        _snapshot.value = bundle.snapshot
        _status.value = SyncStatus.Idle
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        store.clear()
        _definitions.value = emptyMap()
        _snapshot.value = null
        _earnings.value = emptyMap()
        _status.value = SyncStatus.Idle
    }

    fun clearError() {
        if (_status.value is SyncStatus.Failed) _status.value = SyncStatus.Idle
    }

    /**
     * Refreshes the account. The quick part (level, trophy lists, play time, presence, current game) lands
     * first so the home screen updates within seconds; with [includeHistory] it then fetches per-trophy
     * history for every list that changed since the last sync, which powers the statistics.
     */
    suspend fun sync(includeHistory: Boolean = true) {
        if (!syncMutex.tryLock()) return
        try {
            val previous = _snapshot.value
            if (previous?.isDemo == true) {
                val nowPlaying = NowPlayingResolver.resolve(
                    previous.titles, previous.played, previous.presence, previous.titleIdMap, pinnedGame(),
                )
                val updated = previous.copy(syncedAt = clock(), nowPlaying = nowPlaying)
                _snapshot.value = updated
                withContext(Dispatchers.IO) { store.saveSnapshot(updated) }
                return
            }
            _status.value = SyncStatus.Running("Checking your trophy level…")
            val summaryDto = api.trophySummary()
            val accountId = summaryDto.accountId
            val profile = optional { api.profile(accountId) }

            _status.value = SyncStatus.Running("Loading your games…")
            val titles = fetchAllTitles()
            val played = optional { fetchPlayedGames() } ?: previous?.played.orEmpty()
            val presence = optional { api.presence(accountId) }?.let { Mappers.presence(it.basicPresence) }

            val idMap = (previous?.titleIdMap ?: emptyMap()).toMutableMap()
            optional { learnTitleIds(accountId, played, presence, idMap) }
            val nowPlaying = NowPlayingResolver.resolve(titles, played, presence, idMap, pinnedGame())

            val snapshot = Snapshot(
                profile = Mappers.profile(accountId, profile),
                summary = Mappers.summary(summaryDto),
                titles = titles,
                played = played,
                presence = presence,
                nowPlaying = nowPlaying,
                titleIdMap = idMap,
                syncedAt = clock(),
            )
            _snapshot.value = snapshot
            withContext(Dispatchers.IO) { store.saveSnapshot(snapshot) }

            // The game you're playing always gets fresh trophy data and definitions.
            nowPlaying?.let { np -> titles.firstOrNull { it.id == np.gameId } }?.let { game ->
                _status.value = SyncStatus.Running("Updating ${game.name}…")
                fetchTitleTrophies(game)
                optional { definitions(game.id) }
            }

            if (includeHistory) syncHistory(titles)
            _status.value = SyncStatus.Idle
        } catch (e: CancellationException) {
            _status.value = SyncStatus.Idle
            throw e
        } catch (e: SessionExpiredException) {
            _status.value = SyncStatus.Failed(e.message ?: "Please sign in again.", sessionExpired = true)
        } catch (e: PsnAuthException) {
            _status.value = SyncStatus.Failed(e.message ?: "Please sign in again.", sessionExpired = true)
        } catch (e: RateLimitedException) {
            _status.value = SyncStatus.Failed(e.message!!)
        } catch (e: PsnApiException) {
            _status.value = SyncStatus.Failed(e.message ?: "PlayStation Network error.")
        } catch (e: IOException) {
            _status.value = SyncStatus.Failed("Couldn't reach PlayStation Network. Check your connection.")
        } catch (e: Exception) {
            _status.value = SyncStatus.Failed("Sync failed: ${e.message ?: e.javaClass.simpleName}")
        } finally {
            syncMutex.unlock()
        }
    }

    /** Forgets the per-trophy history and downloads it again. */
    suspend fun resyncAll() {
        saveEarnings(emptyMap())
        sync(includeHistory = true)
    }

    /** Re-evaluates the current game after the user pins or unpins one, without a network round trip. */
    suspend fun repickNowPlaying() {
        val snap = _snapshot.value ?: return
        val np = NowPlayingResolver.resolve(snap.titles, snap.played, snap.presence, snap.titleIdMap, pinnedGame())
        val updated = snap.copy(nowPlaying = np)
        _snapshot.value = updated
        withContext(Dispatchers.IO) { store.saveSnapshot(updated) }
    }

    suspend fun refreshGame(gameId: String) {
        val snap = _snapshot.value ?: return
        if (snap.isDemo) return
        val game = snap.title(gameId) ?: return
        try {
            fetchTitleTrophies(game)
            definitions(gameId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SessionExpiredException) {
            _status.value = SyncStatus.Failed(e.message ?: "Please sign in again.", sessionExpired = true)
        } catch (e: Exception) {
            _status.value = SyncStatus.Failed(e.message ?: "Couldn't load ${game.name}.")
        }
    }

    /** Definitions from memory or disk, without touching the network. */
    suspend fun cachedDefinitions(gameId: String): TitleDefinitions? {
        _definitions.value[gameId]?.let { return it }
        val fromDisk = withContext(Dispatchers.IO) { store.loadDefinitions(gameId) } ?: return null
        remember(fromDisk)
        return fromDisk
    }

    /** Definitions from memory, disk, or PSN (then cached). */
    suspend fun definitions(gameId: String): TitleDefinitions? = defsMutex.withLock {
        cachedDefinitions(gameId)?.let { return it }
        val snap = _snapshot.value ?: return null
        if (snap.isDemo) return null
        val game = snap.title(gameId) ?: return null
        val trophies = api.titleTrophies(game.id, game.service).trophies.map(Mappers::def)
        val groups = optional { api.titleGroups(game.id, game.service) }?.trophyGroups?.map(Mappers::group).orEmpty()
        val result = TitleDefinitions(game.id, trophies, groups, fetchedAt = clock())
        withContext(Dispatchers.IO) { store.saveDefinitions(result) }
        remember(result)
        result
    }

    private fun remember(defs: TitleDefinitions) {
        _definitions.value = _definitions.value + (defs.titleId to defs)
    }

    suspend fun ensureDefinitions(gameIds: Collection<String>) {
        for (id in gameIds.distinct()) {
            try {
                definitions(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                break // Best effort: names are a nicety for the stats lists.
            }
        }
    }

    // --- internals ---------------------------------------------------------------------------

    private suspend fun fetchAllTitles(): List<GameTitle> {
        val all = mutableListOf<GameTitle>()
        var offset = 0
        while (true) {
            val page = api.trophyTitles(limit = 800, offset = offset)
            all += page.trophyTitles.map(Mappers::title)
            val next = page.nextOffset
            if (next == null || next <= offset || page.trophyTitles.isEmpty() || all.size >= page.totalItemCount) break
            offset = next
        }
        return all.distinctBy { it.id }.sortedByDescending { it.lastUpdated }
    }

    private suspend fun fetchPlayedGames(): List<PlayedGame> {
        val all = mutableListOf<PlayedGame>()
        var offset = 0
        while (all.size < MAX_PLAYED_GAMES) {
            val page = api.playedGames(limit = 200, offset = offset)
            all += page.titles.map(Mappers::played)
            val next = page.nextOffset
            if (next == null || next <= offset || page.titles.isEmpty() || all.size >= page.totalItemCount) break
            offset = next
        }
        return all.sortedByDescending { it.lastPlayed ?: 0L }
    }

    /** Links product ids (CUSA/PPSA) of the current and most recently played games to trophy lists. */
    private suspend fun learnTitleIds(
        accountId: String,
        played: List<PlayedGame>,
        presence: Presence?,
        idMap: MutableMap<String, String>,
    ) {
        val wanted = buildList {
            presence?.gameTitleId?.let(::add)
            played.take(RECENT_GAMES_TO_LINK).forEach { add(it.titleId) }
        }.distinct().filter { it !in idMap }
        for (batch in wanted.chunked(5)) {
            val response = api.trophyTitlesForProductIds(accountId, batch)
            for (id in batch) {
                val match = response.titles.firstOrNull { it.npTitleId == id }?.trophyTitles?.firstOrNull()
                idMap[id] = match?.npCommunicationId.orEmpty() // "" = no trophy list; don't ask again
            }
        }
    }

    private suspend fun syncHistory(titles: List<GameTitle>) {
        val ids = titles.map { it.id }.toSet()
        val current = _earnings.value.filterKeys { it in ids }
        val stale = titles.filter { t -> current[t.id]?.let { it.lastUpdated < t.lastUpdated } ?: true }
        if (stale.isEmpty()) {
            if (current.size != _earnings.value.size) saveEarnings(current)
            return
        }
        var done = 0
        _status.value = SyncStatus.Running("Syncing trophy history", 0, stale.size)
        try {
            for (chunk in stale.chunked(HISTORY_PARALLELISM)) {
                coroutineScope {
                    chunk.map { game -> async { fetchTitleTrophies(game, persist = false) } }.awaitAll()
                }
                done += chunk.size
                _status.value = SyncStatus.Running("Syncing trophy history", done, stale.size)
                if (done % SAVE_EVERY == 0) persistEarnings()
            }
        } finally {
            persistEarnings()
        }
    }

    private suspend fun fetchTitleTrophies(game: GameTitle, persist: Boolean = true) {
        val response = api.userTrophies(game.id, game.service)
        val entry = TitleTrophies(game.id, game.lastUpdated, response.trophies.map(Mappers::earned))
        earningsMutex.withLock { _earnings.value = _earnings.value + (game.id to entry) }
        if (persist) persistEarnings()
    }

    private suspend fun persistEarnings() = withContext(Dispatchers.IO) {
        store.saveEarnings(_earnings.value)
    }

    private suspend fun saveEarnings(map: Map<String, TitleTrophies>) {
        earningsMutex.withLock { _earnings.value = map }
        persistEarnings()
    }

    /** Runs a call whose failure shouldn't fail the sync. Auth and rate-limit errors still propagate. */
    private suspend fun <T> optional(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: SessionExpiredException) {
        throw e
    } catch (e: RateLimitedException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val MAX_PLAYED_GAMES = 1000
        const val RECENT_GAMES_TO_LINK = 10
        const val HISTORY_PARALLELISM = 4
        const val SAVE_EVERY = 20
    }
}

data class DataBundle(
    val snapshot: Snapshot,
    val earnings: Map<String, TitleTrophies>,
    val definitions: List<TitleDefinitions>,
)

/** Decides which game the home screen treats as "current". Pure, so it is unit tested. */
object NowPlayingResolver {
    fun resolve(
        titles: List<GameTitle>,
        played: List<PlayedGame>,
        presence: Presence?,
        idMap: Map<String, String>,
        pinned: String?,
    ): NowPlaying? {
        if (titles.isEmpty()) return null
        val ids = titles.associateBy { it.id }
        pinned?.takeIf { it in ids }?.let { return NowPlaying(it, NowPlayingSource.PINNED) }

        if (presence?.online == true) {
            val gameId = presence.gameTitleId?.let { idMap[it] }?.takeIf { it in ids }
                ?: presence.gameName?.let { matchByName(it, titles) }
            if (gameId != null) return NowPlaying(gameId, NowPlayingSource.PLAYING_NOW)
        }

        val latestTrophy = titles.maxByOrNull { it.lastUpdated }!!
        val lastPlayed = played.filter { it.lastPlayed != null }.maxByOrNull { it.lastPlayed!! }
        if (lastPlayed != null && lastPlayed.lastPlayed!! >= latestTrophy.lastUpdated) {
            val gameId = gameIdFor(lastPlayed, titles, idMap)
            if (gameId != null) return NowPlaying(gameId, NowPlayingSource.LAST_PLAYED, lastPlayed.lastPlayed)
        }
        return NowPlaying(latestTrophy.id, NowPlayingSource.LATEST_TROPHY, latestTrophy.lastUpdated)
    }

    fun gameIdFor(game: PlayedGame, titles: List<GameTitle>, idMap: Map<String, String>): String? {
        val ids = titles.mapTo(HashSet()) { it.id }
        (listOf(game.titleId) + game.relatedTitleIds).forEach { pid ->
            idMap[pid]?.takeIf { it in ids }?.let { return it }
        }
        return matchByName(game.name, titles)
    }

    /** The played-games entry (with play time) for a trophy list, if one can be linked. */
    fun playedFor(gameId: String, snapshot: Snapshot): PlayedGame? {
        val linked = snapshot.played.filter { p ->
            snapshot.titleIdMap[p.titleId] == gameId || p.relatedTitleIds.any { snapshot.titleIdMap[it] == gameId }
        }
        if (linked.isNotEmpty()) return linked.maxByOrNull { it.playMinutes }
        val title = snapshot.title(gameId) ?: return null
        val key = Mappers.nameKey(title.name)
        if (key.isEmpty()) return null
        return snapshot.played.filter { Mappers.nameKey(it.name) == key }.maxByOrNull { it.playMinutes }
    }

    private fun matchByName(name: String, titles: List<GameTitle>): String? {
        val key = Mappers.nameKey(name)
        if (key.isEmpty()) return null
        return titles.filter { Mappers.nameKey(it.name) == key }.maxByOrNull { it.lastUpdated }?.id
    }
}
