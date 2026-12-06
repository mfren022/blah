package com.trophytracker.app.data.model

import kotlinx.serialization.Serializable

/** Trophy grade. Point values are the community-standard weights used by the PSN level system. */
@Serializable
enum class Grade(val points: Int, val label: String) {
    PLATINUM(300, "Platinum"),
    GOLD(90, "Gold"),
    SILVER(30, "Silver"),
    BRONZE(15, "Bronze");

    companion object {
        fun fromApi(value: String?): Grade = when (value?.lowercase()) {
            "platinum" -> PLATINUM
            "gold" -> GOLD
            "silver" -> SILVER
            else -> BRONZE
        }
    }
}

@Serializable
data class Counts(
    val platinum: Int = 0,
    val gold: Int = 0,
    val silver: Int = 0,
    val bronze: Int = 0,
) {
    val total: Int get() = platinum + gold + silver + bronze
    val points: Int get() = platinum * Grade.PLATINUM.points + gold * Grade.GOLD.points +
        silver * Grade.SILVER.points + bronze * Grade.BRONZE.points

    operator fun get(grade: Grade): Int = when (grade) {
        Grade.PLATINUM -> platinum
        Grade.GOLD -> gold
        Grade.SILVER -> silver
        Grade.BRONZE -> bronze
    }

    operator fun plus(other: Counts) = Counts(
        platinum + other.platinum, gold + other.gold, silver + other.silver, bronze + other.bronze,
    )

    fun plus(grade: Grade, n: Int = 1): Counts = when (grade) {
        Grade.PLATINUM -> copy(platinum = platinum + n)
        Grade.GOLD -> copy(gold = gold + n)
        Grade.SILVER -> copy(silver = silver + n)
        Grade.BRONZE -> copy(bronze = bronze + n)
    }
}

@Serializable
data class Profile(
    val accountId: String,
    val onlineId: String,
    val avatarUrl: String? = null,
    val isPlus: Boolean = false,
    val aboutMe: String? = null,
)

@Serializable
data class TrophySummary(
    val level: Int,
    /** Percent progress towards the next level, 0-100. */
    val progress: Int,
    /** 1-10: 1-3 bronze, 4-6 silver, 7-9 gold, 10 platinum. */
    val tier: Int,
    val earned: Counts,
)

/** One trophy list ("trophy title") on the account. */
@Serializable
data class GameTitle(
    /** npCommunicationId, e.g. NPWR12345_00. */
    val id: String,
    /** "trophy" for PS3/PS4/Vita, "trophy2" for PS5. */
    val service: String,
    val name: String,
    val iconUrl: String? = null,
    val platforms: List<String> = emptyList(),
    val defined: Counts = Counts(),
    val earned: Counts = Counts(),
    /** Percent complete, 0-100 (point weighted, as reported by PSN). */
    val progress: Int = 0,
    val hasGroups: Boolean = false,
    /** Epoch millis of the last trophy activity on this list. */
    val lastUpdated: Long = 0,
) {
    val platformLabel: String get() = platforms.joinToString(" · ")
    val hasPlatinum: Boolean get() = defined.platinum > 0
    val earnedPlatinum: Boolean get() = earned.platinum > 0
    val isComplete: Boolean get() = progress >= 100
}

/** The user's state for one trophy of a title. Enough to drive every statistic without trophy names. */
@Serializable
data class EarnedTrophy(
    val id: Int,
    val grade: Grade,
    val earned: Boolean,
    val earnedAt: Long? = null,
    /** Percent of players who earned it, if PSN reports it. */
    val rate: Float? = null,
    /** PSN rarity tier: 0 ultra rare, 1 very rare, 2 rare, 3 common. */
    val rare: Int? = null,
    val hidden: Boolean = false,
    /** Current value for progress-tracked trophies (PS5). */
    val progress: Long? = null,
    /** Percent towards the target for progress-tracked trophies (PS5). */
    val progressRate: Int? = null,
    val target: Long? = null,
)

@Serializable
data class TitleTrophies(
    val titleId: String,
    /** The title's lastUpdated when this list was fetched; used for incremental sync. */
    val lastUpdated: Long,
    val trophies: List<EarnedTrophy>,
)

@Serializable
data class TrophyDef(
    val id: Int,
    val grade: Grade,
    val name: String,
    val detail: String = "",
    val iconUrl: String? = null,
    val groupId: String = "default",
    val hidden: Boolean = false,
    val target: Long? = null,
)

@Serializable
data class GroupDef(
    val id: String,
    val name: String,
    val iconUrl: String? = null,
    val defined: Counts = Counts(),
)

/** Names, descriptions and icons for one title's trophies. Cached; they rarely change. */
@Serializable
data class TitleDefinitions(
    val titleId: String,
    val trophies: List<TrophyDef>,
    val groups: List<GroupDef>,
    val fetchedAt: Long = 0,
)

/** A game from the played-games list (PS4/PS5 only), which carries play time. */
@Serializable
data class PlayedGame(
    /** Product title id, e.g. PPSA01234_00. */
    val titleId: String,
    val name: String,
    val imageUrl: String? = null,
    val category: String = "",
    val playCount: Int = 0,
    val firstPlayed: Long? = null,
    val lastPlayed: Long? = null,
    val playMinutes: Long = 0,
    /** Other title ids of the same game (e.g. regional or PS4/PS5 editions). */
    val relatedTitleIds: List<String> = emptyList(),
)

@Serializable
data class Presence(
    val online: Boolean,
    val platform: String? = null,
    val lastOnline: Long? = null,
    val gameTitleId: String? = null,
    val gameName: String? = null,
    val gameIconUrl: String? = null,
)

@Serializable
enum class NowPlayingSource { PLAYING_NOW, PINNED, LAST_PLAYED, LATEST_TROPHY }

@Serializable
data class NowPlaying(
    val gameId: String,
    val source: NowPlayingSource,
    /** When the game was last played (LAST_PLAYED) or last earned in (LATEST_TROPHY). */
    val since: Long? = null,
)

/** Everything the home screen and the widget need. Small, so it loads instantly from disk. */
@Serializable
data class Snapshot(
    val profile: Profile,
    val summary: TrophySummary,
    val titles: List<GameTitle>,
    val played: List<PlayedGame> = emptyList(),
    val presence: Presence? = null,
    val nowPlaying: NowPlaying? = null,
    /** Product title id (CUSA/PPSA...) -> npCommunicationId, learned from PSN lookups. */
    val titleIdMap: Map<String, String> = emptyMap(),
    val syncedAt: Long = 0,
    val isDemo: Boolean = false,
) {
    fun title(id: String): GameTitle? = titles.firstOrNull { it.id == id }
}

/** One trophy with both the user's state and its definition, for display. */
data class TrophyItem(
    val def: TrophyDef?,
    val state: EarnedTrophy,
) {
    val id: Int get() = state.id
    val grade: Grade get() = state.grade
    val name: String get() = def?.name ?: "${grade.label} trophy #${state.id}"
    val hidden: Boolean get() = state.hidden || def?.hidden == true
}
