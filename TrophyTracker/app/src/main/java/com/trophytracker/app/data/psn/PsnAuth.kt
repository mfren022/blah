package com.trophytracker.app.data.psn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder

class PsnAuthException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Sony account OAuth, using the same client the PlayStation App uses (as documented by psn-api).
 *
 * Two ways in:
 *  - In-app sign-in: a WebView opens [authorizeUrl]; after the user signs in, Sony redirects to
 *    [REDIRECT_URI] with `?code=...`, which the app intercepts and passes to [exchangeCodeForTokens].
 *  - NPSSO token: the user copies the `npsso` value from [SSO_COOKIE_URL]; [exchangeNpssoForCode]
 *    turns it into an authorization code without a browser.
 */
class PsnAuth(
    private val http: OkHttpClient,
    private val authBase: String = AUTH_BASE,
) {
    companion object {
        const val AUTH_BASE = "https://ca.account.sony.com/api/authz/v3/oauth"
        const val CLIENT_ID = "09515159-7237-4370-9b40-3806e67c0891"
        const val REDIRECT_URI = "com.scee.psxandroid.scecompcall://redirect"
        const val SCOPE = "psn:mobile.v2.core psn:clientapp"
        const val SSO_COOKIE_URL = "https://ca.account.sony.com/api/v1/ssocookie"
        const val PLAYSTATION_SIGN_IN_URL = "https://www.playstation.com/"
        private const val BASIC_AUTH =
            "Basic MDk1MTUxNTktNzIzNy00MzcwLTliNDAtMzgwNmU2N2MwODkxOnVjUGprYTV0bnRCMktxc1A="

        fun authorizeUrl(base: String = AUTH_BASE): String =
            "$base/authorize?access_type=offline&client_id=$CLIENT_ID" +
                "&redirect_uri=${enc(REDIRECT_URI)}&response_type=code&scope=${enc(SCOPE)}"

        fun isRedirect(url: String): Boolean = url.startsWith("com.scee.psxandroid.scecompcall:")

        /** Pulls the `code` query parameter out of the OAuth redirect URL. */
        fun extractCode(url: String): String? {
            val match = Regex("[?&]code=([^&#]+)").find(url) ?: return null
            return URLDecoder.decode(match.groupValues[1], "UTF-8").takeIf { it.isNotBlank() }
        }

        /**
         * Accepts what people actually paste: the bare token, `npsso=...`, or the whole
         * `{"npsso":"..."}` JSON from the ssocookie page.
         */
        fun cleanNpsso(input: String): String {
            val trimmed = input.trim()
            Regex("\"npsso\"\\s*:\\s*\"([^\"]+)\"").find(trimmed)?.let { return it.groupValues[1] }
            return trimmed.removePrefix("npsso=").trim().trim('"')
        }

        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    }

    private val noRedirects: OkHttpClient by lazy {
        http.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    suspend fun exchangeNpssoForCode(npsso: String): String = withContext(Dispatchers.IO) {
        val token = cleanNpsso(npsso)
        if (token.length < 20) throw PsnAuthException("That doesn't look like an NPSSO token. It should be 64 characters long.")
        val request = Request.Builder()
            .url(authorizeUrl(authBase))
            .header("Cookie", "npsso=$token")
            .get()
            .build()
        noRedirects.newCall(request).execute().use { response ->
            val location = response.header("Location").orEmpty()
            extractCode(location)
                ?: throw PsnAuthException(
                    "PlayStation didn't accept that NPSSO token (HTTP ${response.code}). " +
                        "Sign in at playstation.com again and copy a fresh token.",
                )
        }
    }

    suspend fun exchangeCodeForTokens(code: String): TokenResponse = tokenRequest(
        FormBody.Builder()
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("grant_type", "authorization_code")
            .add("token_format", "jwt")
            .build(),
    )

    suspend fun refresh(refreshToken: String): TokenResponse = tokenRequest(
        FormBody.Builder()
            .add("refresh_token", refreshToken)
            .add("grant_type", "refresh_token")
            .add("token_format", "jwt")
            .add("scope", SCOPE)
            .build(),
    )

    private suspend fun tokenRequest(body: FormBody): TokenResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$authBase/token")
            .header("Authorization", BASIC_AUTH)
            .post(body)
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw PsnAuthException("Sign-in failed (HTTP ${response.code}). Please sign in again.")
            }
            try {
                PsnJson.decodeFromString(TokenResponse.serializer(), text)
            } catch (e: Exception) {
                throw PsnAuthException("Unexpected sign-in response from PlayStation.", e)
            }
        }
    }
}
