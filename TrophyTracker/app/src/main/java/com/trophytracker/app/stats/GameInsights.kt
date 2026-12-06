package com.trophytracker.app.stats

import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.EarnedTrophy
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.GroupDef
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophyItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class GroupProgress(val group: GroupDef, val earned: Counts, val defined: Counts) {
    val percent: Int get() = if (defined.total == 0) 0 else (earned.total * 100 / defined.total)
}

data class GameInsights(
    val items: List<TrophyItem>,
    /** Unearned trophies, most commonly earned first: what to go for next. */
    val nextUp: List<TrophyItem>,
    val recent: List<TrophyItem>,
    val rarestEarned: List<TrophyItem>,
    val groups: List<GroupProgress>,
    /** Running count of trophies earned in this game, one point per day with activity. */
    val pace: List<Pair<LocalDate, Int>>,
    val firstEarned: Long?,
    val lastEarned: Long?,
    val activeDays: Int,
    val earnedToday: Int,
    val pointsEarned: Int,
    val pointsTotal: Int,
    /** Percent of players with the platinum, if the game has one. */
    val platinumRate: Float?,
    val platinumEarned: Boolean,
)

object GameInsightsEngine {
    fun compute(
        title: GameTitle,
        progress: TitleTrophies?,
        defs: TitleDefinitions?,
        now: Long,
        zone: ZoneId,
    ): GameInsights {
        val defsById = defs?.trophies?.associateBy { it.id }.orEmpty()
        val states: List<EarnedTrophy> = progress?.trophies
            ?: defs?.trophies?.map { EarnedTrophy(it.id, it.grade, earned = false, hidden = it.hidden, target = it.target) }
            ?: emptyList()
        val items = states.map { TrophyItem(defsById[it.id], it) }.sortedBy { it.id }

        val earned = items.filter { it.state.earned }
        val unearned = items.filter { !it.state.earned }

        val nextUp = unearned
            .filter { it.grade != Grade.PLATINUM }
            .sortedWith(
                compareByDescending<TrophyItem> { it.state.progressRate ?: -1 }
                    .thenByDescending { it.state.rate ?: -1f },
            )

        val recent = earned.filter { it.state.earnedAt != null }.sortedByDescending { it.state.earnedAt }
        val rarest = earned.filter { it.state.rate != null }.sortedBy { it.state.rate }

        val groupDefs = defs?.groups.orEmpty().ifEmpty {
            listOf(GroupDef("default", "Base game", null, title.defined))
        }
        val groups = groupDefs.map { g ->
            val inGroup = items.filter { (it.def?.groupId ?: "default") == g.id }
            val definedCounts = inGroup.fold(Counts()) { acc, t -> acc.plus(t.grade) }
            val earnedCounts = inGroup.filter { it.state.earned }.fold(Counts()) { acc, t -> acc.plus(t.grade) }
            GroupProgress(g, earnedCounts, if (definedCounts.total > 0) definedCounts else g.defined)
        }

        val dates = earned.mapNotNull { it.state.earnedAt }.sorted()
        val byDay = dates.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount().toSortedMap()
        var running = 0
        val pace = byDay.map { (day, n) -> running += n; day to running }
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()

        val platinum = items.firstOrNull { it.grade == Grade.PLATINUM }
        val pointsTotal = if (items.isNotEmpty()) items.sumOf { it.grade.points } else title.defined.points
        val pointsEarned = if (items.isNotEmpty()) earned.sumOf { it.grade.points } else title.earned.points

        return GameInsights(
            items = items,
            nextUp = nextUp,
            recent = recent,
            rarestEarned = rarest,
            groups = groups,
            pace = pace,
            firstEarned = dates.firstOrNull(),
            lastEarned = dates.lastOrNull(),
            activeDays = byDay.size,
            earnedToday = byDay[today] ?: 0,
            pointsEarned = pointsEarned,
            pointsTotal = pointsTotal,
            platinumRate = platinum?.state?.rate,
            platinumEarned = platinum?.state?.earned == true,
        )
    }
}
