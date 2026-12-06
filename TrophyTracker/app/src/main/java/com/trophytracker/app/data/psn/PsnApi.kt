package com.trophytracker.app.data.psn

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.DeserializationStrategy
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale

open class PsnApiException(val status: Int, message: String) : IOException(message)
class RateLimitedException : PsnApiException(429, "PlayStation is rate-limiting requests. Try again in a few minutes.")
class SessionExpiredException : PsnApiException(401, "Your PlayStation sign-in has expired. Please sign in again.")

/** Supplies bearer tokens; [refresh] is called once when the API answers 401. */
interface TokenProvider {
    suspend fun accessToken(): String
    suspend fun refresh(): String
}

/**
 * Read-only client for the trophy, game-list and profile endpoints the PlayStation App uses.
 * Endpoint shapes follow the open-source psn-api project.
 */
class PsnApi(
    private val http: OkHttpClient,
    private val tokens: TokenProvider,
    private val baseUrl: String = BASE_URL,
    private val locale: () -> Locale = { Locale.getDefault() },
) {
    companion object {
        const val BASE_URL = "https://m.np.playstation.com/api"
        const val ME = "me"
    }

    suspend fun trophySummary(): TrophySummaryDto =
        get("/trophy/v1/users/$ME/trophySummary", emptyMap(), TrophySummaryDto.serializer())

    /** One page of the user's trophy lists, most recently updated first. PSN allows up to 800 per page. */
    suspend fun trophyTitles(limit: Int = 800, offset: Int = 0): TrophyTitlesResponse =
        get(
            "/trophy/v1/users/$ME/trophyTitles",
            mapOf("limit" to "$limit", "offset" to "$offset"),
            TrophyTitlesResponse.serializer(),
        )

    /** Names, descriptions and icons of every trophy in a title. */
    suspend fun titleTrophies(npCommunicationId: String, service: String): TitleTrophiesResponse =
        get(
            "/trophy/v1/npCommunicationIds/$npCommunicationId/trophyGroups/all/trophies",
            mapOf("npServiceName" to service, "limit" to "1000"),
            TitleTrophiesResponse.serializer(),
        )

    /** The user's earned state, dates, rarity and progress for every trophy in a title. */
    suspend fun userTrophies(npCommunicationId: String, service: String): UserTrophiesResponse =
        get(
            "/trophy/v1/users/$ME/npCommunicationIds/$npCommunicationId/trophyGroups/all/trophies",
            mapOf("npServiceName" to service, "limit" to "1000"),
            UserTrophiesResponse.serializer(),
        )

    /** Base game and DLC groups of a title. */
    suspend fun titleGroups(npCommunicationId: String, service: String): TitleTrophyGroupsResponse =
        get(
            "/trophy/v1/npCommunicationIds/$npCommunicationId/trophyGroups",
            mapOf("npServiceName" to service),
            TitleTrophyGroupsResponse.serializer(),
        )

    /** Maps product title ids (CUSA/PPSA...) to trophy lists. PSN accepts at most 5 ids per call. */
    suspend fun trophyTitlesForProductIds(accountId: String, npTitleIds: List<String>): TitlesByNpTitleIdResponse {
        require(npTitleIds.size in 1..5) { "PSN accepts 1-5 title ids per call" }
        return get(
            "/trophy/v1/users/$accountId/titles/trophyTitles",
            mapOf("npTitleIds" to npTitleIds.joinToString(",")),
            TitlesByNpTitleIdResponse.serializer(),
        )
    }

    suspend fun profile(accountId: String): ProfileDto =
        get("/userProfile/v1/internal/users/$accountId/profiles", emptyMap(), ProfileDto.serializer())

    suspend fun presence(accountId: String): PresenceResponse =
        get(
            "/userProfile/v1/internal/users/$accountId/basicPresences",
            mapOf("type" to "primary"),
            PresenceResponse.serializer(),
        )

    /** Played PS4/PS5 games with play time, most recently played first. */
    suspend fun playedGames(limit: Int = 200, offset: Int = 0): PlayedGamesResponse =
        get(
            "/gamelist/v2/users/$ME/titles",
            mapOf("categories" to "ps4_game,ps5_native_game", "limit" to "$limit", "offset" to "$offset"),
            PlayedGamesResponse.serializer(),
        )

    private suspend fun <T> get(
        path: String,
        query: Map<String, String>,
        deserializer: DeserializationStrategy<T>,
    ): T = withContext(Dispatchers.IO) {
        val urlBuilder = (baseUrl + path).toHttpUrl().newBuilder()
        query.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }
        val url = urlBuilder.build()

        var token = tokens.accessToken()
        repeat(2) { attempt ->
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept-Language", locale().toLanguageTag())
                .header("Accept", "application/json")
                .get()
                .build()
            http.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                when {
                    response.code == 401 && attempt == 0 -> token = tokens.refresh()
                    response.code == 401 -> throw SessionExpiredException()
                    response.code == 429 -> throw RateLimitedException()
                    !response.isSuccessful -> throw PsnApiException(response.code, describeError(response.code, text))
                    else -> return@withContext PsnJson.decodeFromString(deserializer, text)
                }
            }
        }
        throw SessionExpiredException()
    }

    private fun describeError(code: Int, body: String): String {
        val message = runCatching { PsnJson.decodeFromString(PsnErrorBody.serializer(), body).error?.message }.getOrNull()
        return when {
            code == 403 -> "PlayStation refused access (HTTP 403). The profile or game may be private."
            code == 404 -> "Not found on PlayStation Network (HTTP 404)."
            message != null -> "$message (HTTP $code)"
            else -> "PlayStation Network error (HTTP $code)."
        }
    }
}
