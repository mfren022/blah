package com.trophytracker.app.data

import com.trophytracker.app.data.auth.AuthTokens
import com.trophytracker.app.data.auth.SessionManager
import com.trophytracker.app.data.auth.TokenStorage
import com.trophytracker.app.data.psn.PsnApi
import com.trophytracker.app.data.psn.PsnAuth
import com.trophytracker.app.data.psn.PsnAuthException
import com.trophytracker.app.data.psn.RateLimitedException
import com.trophytracker.app.data.psn.SessionExpiredException
import com.trophytracker.app.data.psn.TokenProvider
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.util.Locale

class InMemoryTokens(var tokens: AuthTokens? = null) : TokenStorage {
    override fun load() = tokens
    override fun save(tokens: AuthTokens) { this.tokens = tokens }
    override fun clear() { tokens = null }
}

class PsnClientTest {
    private lateinit var server: MockWebServer
    private val http = OkHttpClient()

    @Before fun setUp() { server = MockWebServer().apply { start() } }
    @After fun tearDown() { server.shutdown() }

    private fun auth() = PsnAuth(http, server.url("/api/authz/v3/oauth").toString().trimEnd('/'))

    @Test fun npssoExchange_sendsCookieAndReadsCodeFromRedirect() = runTest {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "com.scee.psxandroid.scecompcall://redirect/?code=v3.AbC123&cid=xyz"))
        val code = auth().exchangeNpssoForCode("{\"npsso\":\"${"a".repeat(64)}\"}")
        assertEquals("v3.AbC123", code)
        val req = server.takeRequest()
        assertEquals("npsso=${"a".repeat(64)}", req.getHeader("Cookie"))
        val url = req.requestUrl!!
        assertEquals("/api/authz/v3/oauth/authorize", url.encodedPath)
        assertEquals("09515159-7237-4370-9b40-3806e67c0891", url.queryParameter("client_id"))
        assertEquals("com.scee.psxandroid.scecompcall://redirect", url.queryParameter("redirect_uri"))
        assertEquals("psn:mobile.v2.core psn:clientapp", url.queryParameter("scope"))
        assertEquals("code", url.queryParameter("response_type"))
        assertEquals("offline", url.queryParameter("access_type"))
    }

    @Test fun npssoExchange_rejectedTokenThrows() = runTest {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "https://my.account.sony.com/central/signin/?error=login_required"))
        try {
            auth().exchangeNpssoForCode("b".repeat(64))
            fail("expected PsnAuthException")
        } catch (e: PsnAuthException) {
            assertTrue(e.message!!.contains("NPSSO"))
        }
    }

    @Test fun cleanNpsso_acceptsWhatPeoplePaste() {
        val t = "x".repeat(64)
        assertEquals(t, PsnAuth.cleanNpsso("  $t  "))
        assertEquals(t, PsnAuth.cleanNpsso("npsso=$t"))
        assertEquals(t, PsnAuth.cleanNpsso("{\"npsso\":\"$t\"}"))
        assertEquals(t, PsnAuth.cleanNpsso("{ \"npsso\" : \"$t\" }"))
    }

    @Test fun extractCode_fromRedirectUrls() {
        assertEquals("v3.X", PsnAuth.extractCode("com.scee.psxandroid.scecompcall://redirect/?code=v3.X&cid=1"))
        assertEquals("v3.Y", PsnAuth.extractCode("com.scee.psxandroid.scecompcall://redirect?cid=1&code=v3.Y"))
        assertNull(PsnAuth.extractCode("com.scee.psxandroid.scecompcall://redirect/?error=access_denied"))
        assertTrue(PsnAuth.isRedirect("com.scee.psxandroid.scecompcall://redirect/?code=1"))
    }

    @Test fun codeExchange_postsFormWithBasicAuth() = runTest {
        server.enqueue(MockResponse().setBody(Fixtures.TOKENS))
        val tokens = auth().exchangeCodeForTokens("v3.code")
        assertEquals("access-1", tokens.accessToken)
        assertEquals("refresh-1", tokens.refreshToken)
        assertEquals(3599L, tokens.expiresIn)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/authz/v3/oauth/token", req.path)
        assertEquals("Basic MDk1MTUxNTktNzIzNy00MzcwLTliNDAtMzgwNmU2N2MwODkxOnVjUGprYTV0bnRCMktxc1A=", req.getHeader("Authorization"))
        assertTrue(req.getHeader("Content-Type")!!.startsWith("application/x-www-form-urlencoded"))
        val body = req.body.readUtf8()
        assertTrue(body, body.contains("code=v3.code"))
        assertTrue(body, body.contains("grant_type=authorization_code"))
        assertTrue(body, body.contains("token_format=jwt"))
        assertTrue(body, body.contains("redirect_uri=com.scee.psxandroid.scecompcall%3A%2F%2Fredirect"))
    }

    @Test fun sessionManager_refreshesExpiredAccessToken() = runTest {
        var now = 1_000_000L
        val storage = InMemoryTokens(AuthTokens("old", accessExpiresAt = now - 1, refreshToken = "r0", refreshExpiresAt = now + 10_000_000))
        server.enqueue(MockResponse().setBody(Fixtures.TOKENS))
        val session = SessionManager(auth(), storage) { now }
        assertEquals("access-1", session.accessToken())
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("grant_type=refresh_token"))
        assertTrue(body.contains("refresh_token=r0"))
        assertTrue(body.contains("scope=psn%3Amobile.v2.core%20psn%3Aclientapp") || body.contains("scope=psn%3Amobile.v2.core+psn%3Aclientapp"))
        assertEquals("refresh-1", storage.tokens!!.refreshToken)
        // Still valid: no second request.
        now += 60_000
        assertEquals("access-1", session.accessToken())
        assertEquals(1, server.requestCount)
    }

    @Test fun sessionManager_signsOutWhenRefreshFails() = runTest {
        val storage = InMemoryTokens(AuthTokens("old", 0, "r0", Long.MAX_VALUE))
        server.enqueue(MockResponse().setResponseCode(400).setBody("{\"error\":\"invalid_grant\"}"))
        val session = SessionManager(auth(), storage) { 1000L }
        try {
            session.accessToken()
            fail("expected SessionExpiredException")
        } catch (e: SessionExpiredException) {
            assertNull(storage.tokens)
            assertEquals(false, session.signedIn.value)
        }
    }

    private class FakeTokens : TokenProvider {
        var refreshes = 0
        override suspend fun accessToken() = "token-$refreshes"
        override suspend fun refresh(): String { refreshes++; return "token-$refreshes" }
    }

    private fun api(tokens: TokenProvider = FakeTokens()) =
        PsnApi(http, tokens, server.url("/api").toString().trimEnd('/')) { Locale.US }

    @Test fun trophyTitles_requestAndParse() = runTest {
        server.enqueue(MockResponse().setBody(Fixtures.titles()))
        val page = api().trophyTitles(limit = 800, offset = 0)
        val req = server.takeRequest()
        assertEquals("/api/trophy/v1/users/me/trophyTitles?limit=800&offset=0", req.path)
        assertEquals("Bearer token-0", req.getHeader("Authorization"))
        assertEquals("en-US", req.getHeader("Accept-Language"))
        assertEquals(2, page.trophyTitles.size)
        val sky = Mappers.title(page.trophyTitles[0])
        assertEquals("NPWR20001_00", sky.id)
        assertEquals("trophy2", sky.service)
        assertEquals(listOf("PS5"), sky.platforms)
        assertEquals(1, sky.defined.platinum)
        val harbor = Mappers.title(page.trophyTitles[1])
        assertEquals(listOf("PS3", "PSVITA"), harbor.platforms)
        assertEquals(100, harbor.progress)
    }

    @Test fun userTrophies_passesServiceNameAndParsesStringNumbers() = runTest {
        server.enqueue(MockResponse().setBody(Fixtures.SKY_USER_TROPHIES))
        val response = api().userTrophies("NPWR20001_00", "trophy2")
        val req = server.takeRequest()
        assertEquals("/api/trophy/v1/users/me/npCommunicationIds/NPWR20001_00/trophyGroups/all/trophies?npServiceName=trophy2&limit=1000", req.path)
        val trophies = response.trophies.map(Mappers::earned)
        assertEquals(3.1f, trophies[0].rate!!, 0.001f)
        assertEquals(true, trophies[1].earned)
        assertEquals(1796505247000L, trophies[1].earnedAt)
        assertEquals(3L, trophies[2].progress)
        assertEquals(30, trophies[2].progressRate)
        assertEquals(10L, trophies[2].target)
        assertEquals(true, trophies[2].hidden)
    }

    @Test fun unauthorized_refreshesOnceAndRetries() = runTest {
        val tokens = FakeTokens()
        server.enqueue(MockResponse().setResponseCode(401).setBody("{\"error\":{\"code\":2122242,\"message\":\"Invalid token\"}}"))
        server.enqueue(MockResponse().setBody(Fixtures.SUMMARY))
        val summary = api(tokens).trophySummary()
        assertEquals("1234567890123456789", summary.accountId)
        assertEquals(1, tokens.refreshes)
        assertEquals("Bearer token-0", server.takeRequest().getHeader("Authorization"))
        assertEquals("Bearer token-1", server.takeRequest().getHeader("Authorization"))
    }

    @Test fun rateLimit_isReported() = runTest {
        server.enqueue(MockResponse().setResponseCode(429))
        try {
            api().trophySummary()
            fail("expected RateLimitedException")
        } catch (e: RateLimitedException) {
            // expected
        }
    }

    @Test fun productIdLookup_limitsToFiveAndParses() = runTest {
        server.enqueue(MockResponse().setBody(Fixtures.TITLE_ID_LOOKUP))
        val response = api().trophyTitlesForProductIds("123", listOf("PPSA01325_00"))
        assertEquals("/api/trophy/v1/users/123/titles/trophyTitles?npTitleIds=PPSA01325_00", server.takeRequest().path)
        assertEquals("NPWR20001_00", response.titles.single().trophyTitles.single().npCommunicationId)
    }
}
