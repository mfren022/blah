package com.trophytracker.app.data

import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.psn.PsnApi
import com.trophytracker.app.data.psn.TokenProvider
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/** A full sync against a fake PSN, end to end through parsing, caching and now-playing detection. */
class RepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var server: MockWebServer
    private val paths = CopyOnWriteArrayList<String>()
    @Volatile private var skyUpdated = "2026-12-05T21:14:07Z"
    @Volatile private var rateLimitTrophies = false

    @Before fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl!!.encodedPath
                paths += path
                val body = when {
                    path.endsWith("/trophySummary") -> Fixtures.SUMMARY
                    path.endsWith("/profiles") -> Fixtures.PROFILE
                    path.endsWith("/users/me/trophyTitles") -> Fixtures.titles(skyUpdated)
                    path.endsWith("/titles/trophyTitles") -> Fixtures.TITLE_ID_LOOKUP
                    path.startsWith("/api/gamelist/") -> Fixtures.PLAYED
                    path.endsWith("/basicPresences") -> Fixtures.PRESENCE_PLAYING
                    path.contains("/users/me/npCommunicationIds/") -> {
                        if (rateLimitTrophies) return MockResponse().setResponseCode(429)
                        if (path.contains("NPWR20001_00")) Fixtures.SKY_USER_TROPHIES else Fixtures.HARBOR_USER_TROPHIES
                    }
                    path.endsWith("NPWR20001_00/trophyGroups/all/trophies") -> Fixtures.SKY_DEFINITIONS
                    path.endsWith("NPWR20001_00/trophyGroups") -> Fixtures.SKY_GROUPS
                    else -> return MockResponse().setResponseCode(404)
                }
                return MockResponse().setBody(body)
            }
        }
        server.start()
    }

    @After fun tearDown() { server.shutdown() }

    private fun repo(pinned: String? = null): TrophyRepository {
        val tokens = object : TokenProvider {
            override suspend fun accessToken() = "t"
            override suspend fun refresh() = "t"
        }
        val api = PsnApi(OkHttpClient(), tokens, server.url("/api").toString().trimEnd('/')) { Locale.US }
        return TrophyRepository(api, LocalStore(tmp.root), pinnedGame = { pinned }, clock = { 1_800_000_000_000L })
    }

    @Test fun fullSync_buildsSnapshotHistoryAndCurrentGame() = runTest {
        val repo = repo()
        repo.sync()
        assertEquals(SyncStatus.Idle, repo.status.value)
        val snap = repo.snapshot.value!!
        assertEquals("TestPlayer", snap.profile.onlineId)
        assertEquals("1234567890123456789", snap.profile.accountId)
        assertEquals(432, snap.summary.level)
        assertEquals(listOf("NPWR20001_00", "NPWR10002_00"), snap.titles.map { it.id })
        assertEquals(1, snap.played.size)
        assertEquals("NPWR20001_00", snap.titleIdMap["PPSA01325_00"])

        val np = snap.nowPlaying!!
        assertEquals("NPWR20001_00", np.gameId)
        assertEquals(NowPlayingSource.PLAYING_NOW, np.source)

        // History for every title, and definitions for the current game.
        assertEquals(setOf("NPWR20001_00", "NPWR10002_00"), repo.earnings.value.keys)
        val defs = repo.definitions.value["NPWR20001_00"]
        assertNotNull(defs)
        assertEquals("Night Bloom", defs!!.trophies.first { it.id == 2 }.name)
        assertEquals(listOf("Sky Garden", "Moonlight Expansion"), defs.groups.map { it.name })

        // The PS5 title is queried with trophy2, the PS3 one with trophy.
        val requests = server.requestCount
        assertTrue(requests >= 8)

        // Cached to disk: a fresh repository loads the same data without the network.
        val reloaded = repo()
        reloaded.loadCache()
        assertEquals(snap, reloaded.snapshot.value)
        assertEquals(repo.earnings.value, reloaded.earnings.value)
    }

    @Test fun secondSync_onlyRefetchesChangedTitles() = runTest {
        val repo = repo()
        repo.sync()
        paths.clear()
        repo.sync()
        // Nothing changed: the current game is refreshed, the old PS3 list is not fetched again.
        assertEquals(0, paths.count { it.contains("/users/me/npCommunicationIds/NPWR10002_00") })
        assertEquals(1, paths.count { it.contains("/users/me/npCommunicationIds/NPWR20001_00") })
        // Product ids already linked are not looked up again.
        assertEquals(0, paths.count { it.endsWith("/titles/trophyTitles") })

        skyUpdated = "2026-12-06T08:00:00Z"
        paths.clear()
        repo.sync()
        assertEquals(0, paths.count { it.contains("/users/me/npCommunicationIds/NPWR10002_00") })
        assertTrue(paths.count { it.contains("/users/me/npCommunicationIds/NPWR20001_00") } >= 1)
    }

    @Test fun pinnedGame_winsOverPresence() = runTest {
        val repo = repo(pinned = "NPWR10002_00")
        repo.sync()
        val np = repo.snapshot.value!!.nowPlaying!!
        assertEquals("NPWR10002_00", np.gameId)
        assertEquals(NowPlayingSource.PINNED, np.source)
    }

    @Test fun rateLimit_keepsQuickDataAndReportsIt() = runTest {
        rateLimitTrophies = true
        val repo = repo()
        repo.sync()
        val status = repo.status.value
        assertTrue(status is SyncStatus.Failed)
        assertTrue((status as SyncStatus.Failed).message.contains("rate", ignoreCase = true))
        // Level, games and the current game still updated.
        assertEquals(432, repo.snapshot.value!!.summary.level)
    }

    @Test fun demoData_isConsistent() = runTest {
        val bundle = DemoData.generate(1_800_000_000_000L)
        val snap = bundle.snapshot
        val sum = snap.titles.fold(com.trophytracker.app.data.model.Counts()) { a, t -> a + t.earned }
        assertEquals(sum, snap.summary.earned)
        snap.titles.forEach { t ->
            val list = bundle.earnings[t.id]!!
            assertEquals(t.earned.total, list.trophies.count { it.earned })
            assertEquals(t.defined.total, list.trophies.size)
            assertTrue(list.trophies.filter { it.earned }.all { it.earnedAt != null && it.earnedAt!! <= 1_800_000_000_000L })
        }
        assertEquals(NowPlayingSource.PLAYING_NOW, snap.nowPlaying!!.source)
    }
}
