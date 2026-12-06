package com.trophytracker.app.data.psn

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive

/**
 * Wire models for the (unofficial) PlayStation Network mobile API, as documented by the open-source
 * psn-api project. Every field the app does not strictly need is optional, and unknown keys are ignored,
 * so small server-side changes don't break parsing.
 */
val PsnJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
    isLenient = true
}

/** PSN sends some numbers as strings ("12.5") and some strings as numbers. Accept either. */
object FlexibleStringSerializer : KSerializer<String> {
    override val descriptor = PrimitiveSerialDescriptor("FlexibleString", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): String {
        val element = (decoder as JsonDecoder).decodeJsonElement()
        return if (element is JsonPrimitive) element.content else element.toString()
    }
    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("expires_in") val expiresIn: Long = 3600,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("refresh_token_expires_in") val refreshTokenExpiresIn: Long? = null,
    @SerialName("token_type") val tokenType: String? = null,
    val scope: String? = null,
)

@Serializable
data class CountsDto(
    val bronze: Int = 0,
    val silver: Int = 0,
    val gold: Int = 0,
    val platinum: Int = 0,
)

@Serializable
data class TrophySummaryDto(
    val accountId: String,
    @Serializable(with = FlexibleStringSerializer::class) val trophyLevel: String? = null,
    val progress: Int = 0,
    val tier: Int = 1,
    val earnedTrophies: CountsDto = CountsDto(),
)

@Serializable
data class TrophyTitleDto(
    val npServiceName: String = "trophy",
    val npCommunicationId: String,
    val trophySetVersion: String? = null,
    val trophyTitleName: String = "",
    val trophyTitleDetail: String? = null,
    val trophyTitleIconUrl: String? = null,
    val trophyTitlePlatform: String = "",
    val hasTrophyGroups: Boolean = false,
    val definedTrophies: CountsDto = CountsDto(),
    val progress: Int = 0,
    val earnedTrophies: CountsDto = CountsDto(),
    val hiddenFlag: Boolean = false,
    val lastUpdatedDateTime: String? = null,
)

@Serializable
data class TrophyTitlesResponse(
    val trophyTitles: List<TrophyTitleDto> = emptyList(),
    val totalItemCount: Int = 0,
    val nextOffset: Int? = null,
)

@Serializable
data class TitleTrophyDto(
    val trophyId: Int,
    val trophyHidden: Boolean = false,
    val trophyType: String = "bronze",
    val trophyName: String? = null,
    val trophyDetail: String? = null,
    val trophyIconUrl: String? = null,
    val trophyGroupId: String? = null,
    @Serializable(with = FlexibleStringSerializer::class) val trophyProgressTargetValue: String? = null,
)

@Serializable
data class TitleTrophiesResponse(
    val trophies: List<TitleTrophyDto> = emptyList(),
    val totalItemCount: Int = 0,
    val nextOffset: Int? = null,
)

@Serializable
data class UserTrophyDto(
    val trophyId: Int,
    val trophyHidden: Boolean = false,
    val earned: Boolean = false,
    val earnedDateTime: String? = null,
    val trophyType: String = "bronze",
    val trophyRare: Int? = null,
    @Serializable(with = FlexibleStringSerializer::class) val trophyEarnedRate: String? = null,
    @Serializable(with = FlexibleStringSerializer::class) val progress: String? = null,
    val progressRate: Int? = null,
    val progressedDateTime: String? = null,
    @Serializable(with = FlexibleStringSerializer::class) val trophyProgressTargetValue: String? = null,
)

@Serializable
data class UserTrophiesResponse(
    val trophies: List<UserTrophyDto> = emptyList(),
    val totalItemCount: Int = 0,
    val nextOffset: Int? = null,
    val lastUpdatedDateTime: String? = null,
)

@Serializable
data class TrophyGroupDto(
    val trophyGroupId: String,
    val trophyGroupName: String? = null,
    val trophyGroupIconUrl: String? = null,
    val definedTrophies: CountsDto = CountsDto(),
)

@Serializable
data class TitleTrophyGroupsResponse(
    val trophyGroups: List<TrophyGroupDto> = emptyList(),
)

@Serializable
data class TitleIdTrophiesDto(
    val npTitleId: String,
    val trophyTitles: List<TrophyTitleDto> = emptyList(),
)

@Serializable
data class TitlesByNpTitleIdResponse(
    val titles: List<TitleIdTrophiesDto> = emptyList(),
)

@Serializable
data class AvatarDto(val size: String? = null, val url: String? = null)

@Serializable
data class ProfileDto(
    val onlineId: String = "",
    val aboutMe: String? = null,
    val avatars: List<AvatarDto> = emptyList(),
    val isPlus: Boolean = false,
)

@Serializable
data class PlatformInfoDto(
    val onlineStatus: String? = null,
    val platform: String? = null,
    val lastOnlineDate: String? = null,
)

@Serializable
data class GameTitleInfoDto(
    val npTitleId: String? = null,
    val titleName: String? = null,
    val format: String? = null,
    val launchPlatform: String? = null,
    val npTitleIconUrl: String? = null,
    val conceptIconUrl: String? = null,
)

@Serializable
data class BasicPresenceDto(
    val availability: String? = null,
    val primaryPlatformInfo: PlatformInfoDto? = null,
    val lastOnlineDate: String? = null,
    val onlineStatus: String? = null,
    val gameTitleInfoList: List<GameTitleInfoDto> = emptyList(),
)

@Serializable
data class PresenceResponse(val basicPresence: BasicPresenceDto? = null)

@Serializable
data class MediaImageDto(val url: String? = null, val type: String? = null)

@Serializable
data class ConceptMediaDto(val images: List<MediaImageDto> = emptyList())

@Serializable
data class ConceptDto(
    val id: Long? = null,
    val titleIds: List<String> = emptyList(),
    val name: String? = null,
    val media: ConceptMediaDto? = null,
)

@Serializable
data class PlayedTitleDto(
    val titleId: String,
    val name: String? = null,
    val localizedName: String? = null,
    val imageUrl: String? = null,
    val localizedImageUrl: String? = null,
    val category: String? = null,
    val playCount: Int = 0,
    val concept: ConceptDto? = null,
    val firstPlayedDateTime: String? = null,
    val lastPlayedDateTime: String? = null,
    val playDuration: String? = null,
)

@Serializable
data class PlayedGamesResponse(
    val titles: List<PlayedTitleDto> = emptyList(),
    val totalItemCount: Int = 0,
    val nextOffset: Int? = null,
)

@Serializable
data class PsnErrorBody(val error: PsnErrorDto? = null)

@Serializable
data class PsnErrorDto(
    @Serializable(with = FlexibleStringSerializer::class) val code: String? = null,
    val message: String? = null,
)
