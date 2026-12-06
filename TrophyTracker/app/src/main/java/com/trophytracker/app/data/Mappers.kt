package com.trophytracker.app.data

import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.EarnedTrophy
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.GroupDef
import com.trophytracker.app.data.model.PlayedGame
import com.trophytracker.app.data.model.Presence
import com.trophytracker.app.data.model.Profile
import com.trophytracker.app.data.model.TrophyDef
import com.trophytracker.app.data.model.TrophySummary
import com.trophytracker.app.data.psn.BasicPresenceDto
import com.trophytracker.app.data.psn.CountsDto
import com.trophytracker.app.data.psn.PlayedTitleDto
import com.trophytracker.app.data.psn.ProfileDto
import com.trophytracker.app.data.psn.TitleTrophyDto
import com.trophytracker.app.data.psn.TrophyGroupDto
import com.trophytracker.app.data.psn.TrophySummaryDto
import com.trophytracker.app.data.psn.TrophyTitleDto
import com.trophytracker.app.data.psn.UserTrophyDto
import java.time.Duration
import java.time.Instant

/** Converts PSN wire models into the app's own models. Pure functions, unit tested. */
object Mappers {

    fun parseInstant(value: String?): Long? =
        value?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    /** "PT228H56M33S" -> 13736 minutes. */
    fun parseDurationMinutes(value: String?): Long =
        value?.let { runCatching { Duration.parse(it).toMinutes() }.getOrNull() } ?: 0L

    fun counts(dto: CountsDto) = Counts(
        platinum = dto.platinum, gold = dto.gold, silver = dto.silver, bronze = dto.bronze,
    )

    fun summary(dto: TrophySummaryDto) = TrophySummary(
        level = dto.trophyLevel?.toDoubleOrNull()?.toInt() ?: 1,
        progress = dto.progress.coerceIn(0, 100),
        tier = dto.tier.coerceIn(1, 10),
        earned = counts(dto.earnedTrophies),
    )

    fun profile(accountId: String, dto: ProfileDto?) = Profile(
        accountId = accountId,
        onlineId = dto?.onlineId?.takeIf { it.isNotBlank() } ?: "PlayStation player",
        avatarUrl = dto?.avatars
            ?.sortedByDescending { avatarRank(it.size) }
            ?.firstOrNull { !it.url.isNullOrBlank() }?.url,
        isPlus = dto?.isPlus ?: false,
        aboutMe = dto?.aboutMe?.takeIf { it.isNotBlank() },
    )

    private fun avatarRank(size: String?): Int = when (size?.lowercase()) {
        "xl" -> 4
        "l" -> 3
        "m" -> 2
        "s" -> 1
        else -> 0
    }

    fun title(dto: TrophyTitleDto) = GameTitle(
        id = dto.npCommunicationId,
        service = dto.npServiceName.ifBlank { "trophy" },
        name = dto.trophyTitleName.trim().ifBlank { dto.npCommunicationId },
        iconUrl = dto.trophyTitleIconUrl,
        platforms = dto.trophyTitlePlatform.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        defined = counts(dto.definedTrophies),
        earned = counts(dto.earnedTrophies),
        progress = dto.progress.coerceIn(0, 100),
        hasGroups = dto.hasTrophyGroups,
        lastUpdated = parseInstant(dto.lastUpdatedDateTime) ?: 0L,
    )

    fun earned(dto: UserTrophyDto) = EarnedTrophy(
        id = dto.trophyId,
        grade = Grade.fromApi(dto.trophyType),
        earned = dto.earned,
        earnedAt = if (dto.earned) parseInstant(dto.earnedDateTime) else null,
        rate = dto.trophyEarnedRate?.toFloatOrNull(),
        rare = dto.trophyRare,
        hidden = dto.trophyHidden,
        progress = dto.progress?.toDoubleOrNull()?.toLong(),
        progressRate = dto.progressRate,
        target = dto.trophyProgressTargetValue?.toDoubleOrNull()?.toLong(),
    )

    fun def(dto: TitleTrophyDto) = TrophyDef(
        id = dto.trophyId,
        grade = Grade.fromApi(dto.trophyType),
        name = dto.trophyName?.trim().orEmpty().ifBlank { "Trophy #${dto.trophyId}" },
        detail = dto.trophyDetail?.trim().orEmpty(),
        iconUrl = dto.trophyIconUrl,
        groupId = dto.trophyGroupId ?: "default",
        hidden = dto.trophyHidden,
        target = dto.trophyProgressTargetValue?.toDoubleOrNull()?.toLong(),
    )

    fun group(dto: TrophyGroupDto) = GroupDef(
        id = dto.trophyGroupId,
        name = dto.trophyGroupName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (dto.trophyGroupId == "default") "Base game" else "Add-on ${dto.trophyGroupId}",
        iconUrl = dto.trophyGroupIconUrl,
        defined = counts(dto.definedTrophies),
    )

    fun played(dto: PlayedTitleDto) = PlayedGame(
        titleId = dto.titleId,
        name = (dto.localizedName ?: dto.name ?: dto.concept?.name ?: dto.titleId).trim(),
        imageUrl = dto.localizedImageUrl ?: dto.imageUrl
            ?: dto.concept?.media?.images?.firstOrNull { it.type == "MASTER" }?.url
            ?: dto.concept?.media?.images?.firstOrNull()?.url,
        category = dto.category.orEmpty(),
        playCount = dto.playCount,
        firstPlayed = parseInstant(dto.firstPlayedDateTime),
        lastPlayed = parseInstant(dto.lastPlayedDateTime),
        playMinutes = parseDurationMinutes(dto.playDuration),
        relatedTitleIds = dto.concept?.titleIds.orEmpty().filter { it != dto.titleId },
    )

    fun presence(dto: BasicPresenceDto?): Presence? {
        dto ?: return null
        val status = dto.primaryPlatformInfo?.onlineStatus ?: dto.onlineStatus
        val game = dto.gameTitleInfoList.firstOrNull()
        return Presence(
            online = status.equals("online", ignoreCase = true),
            platform = dto.primaryPlatformInfo?.platform?.uppercase(),
            lastOnline = parseInstant(dto.primaryPlatformInfo?.lastOnlineDate ?: dto.lastOnlineDate),
            gameTitleId = game?.npTitleId,
            gameName = game?.titleName,
            gameIconUrl = game?.conceptIconUrl ?: game?.npTitleIconUrl,
        )
    }

    /** Loose name key for matching a played game to its trophy list when PSN gives no id link. */
    fun nameKey(name: String): String = name.lowercase()
        .replace(Regex("[™®©]"), "")
        .replace(Regex("\\b(ps4|ps5|playstation ?[45]|edition|trophies|remastered)\\b"), "")
        .replace(Regex("[^a-z0-9]"), "")
}
