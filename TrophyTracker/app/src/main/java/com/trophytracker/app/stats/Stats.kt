package com.trophytracker.app.stats

import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.PlayedGame
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophySummary
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class StatsRange(val label: String, val days: Long?) {
    DAYS_30("30 days", 30),
    MONTHS_12("12 months", 365),
    ALL("All time", null),
}

enum class BucketUnit { DAY, MONTH, YEAR }

data class TimeBucket(val start: LocalDate, val unit: BucketUnit, val counts: Counts) {
    val total: Int get() = counts.total
}

data class TrophyRef(
    val gameId: String,
    val trophyId: Int,
    val grade: Grade,
    val rate: Float?,
    val earnedAt: Long?,
)

data class Streak(val days: Int, val start: LocalDate?, val end: LocalDate?)

data class LabeledCount(val label: String, val count: Int)

data class PlatformShare(val platform: String, val games: Int, val trophies: Int)

data class PlaytimeEntry(val name: String, val minutes: Long, val gameId: String?)

/** Library-wide numbers that don't depend on the time filter. */
data class LibraryStats(
    val games: Int,
    val gamesStarted: Int,
    val completed: Int,
    val platinums: Int,
    val averageCompletion: Double,
    val totalTrophies: Int,
    val points: Int,
    val unearned: Int,
    val playMinutes: Long,
    val completionHistogram: List<LabeledCount>,
    val platforms: List<PlatformShare>,
    val topPlaytime: List<PlaytimeEntry>,
    val platinumTimeline: List<TrophyRef>,
    /** Unearned trophies that the most players have, most common first. */
    val mostCommonUnearned: List<TrophyRef>,
    /** Earned trophies that the fewest players have, rarest first. */
    val rarestEarned: List<TrophyRef>,
    val historyCoverage: Pair<Int, Int>,
    val longestStreak: Streak,
    val currentStreak: Streak,
)

/** Activity inside the selected time range. */
data class ActivityStats(
    val range: StatsRange,
    val from: LocalDate,
    val to: LocalDate,
    val earned: Counts,
    val timeline: List<TimeBucket>,
    /** Running all-time total at the end of each timeline bucket. */
    val cumulative: List<Pair<LocalDate, Int>>,
    val daily: Map<LocalDate, Int>,
    /** [dayOfWeek 0=Mon..6=Sun][hour 0..23]. */
    val punchCard: Array<IntArray>,
    val rarity: List<LabeledCount>,
    val bestDay: Pair<LocalDate, Int>?,
    val activeDays: Int,
    val gamesTouched: Int,
    val platinums: List<TrophyRef>,
)

data class StatsReport(val library: LibraryStats, val activity: ActivityStats)

/** Turns cached trophy data into the numbers behind every chart. Pure and deterministic for a given clock/zone. */
object StatsEngine {

    val RARITY_BUCKETS = listOf(
        "Under 1%" to (0f to 1f),
        "1–5%" to (1f to 5f),
        "5–10%" to (5f to 10f),
        "10–20%" to (10f to 20f),
        "20–50%" to (20f to 50f),
        "Over 50%" to (50f to 1000f),
    )

    fun compute(
        summary: TrophySummary,
        titles: List<GameTitle>,
        earnings: Map<String, TitleTrophies>,
        played: List<PlayedGame>,
        range: StatsRange,
        now: Long,
        zone: ZoneId,
        playedGameIdFor: (PlayedGame) -> String? = { null },
    ): StatsReport {
        val earnedAll = earnings.values.flatMap { list ->
            list.trophies.filter { it.earned && it.earnedAt != null }.map { t ->
                TrophyRef(list.titleId, t.id, t.grade, t.rate, t.earnedAt)
            }
        }.sortedBy { it.earnedAt }

        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val library = library(summary, titles, earnings, played, earnedAll, today, zone, playedGameIdFor)
        val activity = activity(range, earnedAll, titles, today, zone)
        return StatsReport(library, activity)
    }

    private fun library(
        summary: TrophySummary,
        titles: List<GameTitle>,
        earnings: Map<String, TitleTrophies>,
        played: List<PlayedGame>,
        earnedAll: List<TrophyRef>,
        today: LocalDate,
        zone: ZoneId,
        playedGameIdFor: (PlayedGame) -> String?,
    ): LibraryStats {
        val started = titles.filter { it.earned.total > 0 }
        val histogramLabels = listOf("0–9%", "10–19%", "20–29%", "30–39%", "40–49%", "50–59%", "60–69%", "70–79%", "80–89%", "90–99%", "100%")
        val histogram = IntArray(11)
        titles.forEach { t -> histogram[if (t.progress >= 100) 10 else (t.progress / 10).coerceIn(0, 9)]++ }

        val platformMap = linkedMapOf<String, Pair<Int, Int>>()
        titles.forEach { t ->
            val platform = t.platforms.firstOrNull() ?: "Other"
            val (g, tr) = platformMap[platform] ?: (0 to 0)
            platformMap[platform] = (g + 1) to (tr + t.earned.total)
        }
        val platforms = platformMap.map { (k, v) -> PlatformShare(k, v.first, v.second) }
            .sortedWith(compareByDescending<PlatformShare> { it.trophies }.thenByDescending { it.games })

        val playtime = played.filter { it.playMinutes > 0 }
            .sortedByDescending { it.playMinutes }
            .take(8)
            .map { PlaytimeEntry(it.name, it.playMinutes, playedGameIdFor(it)) }

        val platinums = earnedAll.filter { it.grade == Grade.PLATINUM }.sortedByDescending { it.earnedAt }

        val mostCommon = earnings.values.flatMap { list ->
            list.trophies.filter { !it.earned && it.rate != null && it.grade != Grade.PLATINUM }
                .map { TrophyRef(list.titleId, it.id, it.grade, it.rate, null) }
        }.sortedByDescending { it.rate }.take(10)
        val rarest = earnedAll.filter { it.rate != null && it.grade != Grade.PLATINUM }.sortedBy { it.rate }.take(10)

        val days = earnedAll.mapNotNull { it.earnedAt }
            .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            .toSortedSet()
        val (longest, current) = streaks(days, today)

        val defined = titles.fold(Counts()) { acc, t -> acc + t.defined }
        val earnedTotal = titles.fold(Counts()) { acc, t -> acc + t.earned }

        return LibraryStats(
            games = titles.size,
            gamesStarted = started.size,
            completed = titles.count { it.isComplete },
            platinums = summary.earned.platinum,
            averageCompletion = if (titles.isEmpty()) 0.0 else titles.sumOf { it.progress }.toDouble() / titles.size,
            totalTrophies = summary.earned.total,
            points = summary.earned.points,
            unearned = (defined.total - earnedTotal.total).coerceAtLeast(0),
            playMinutes = played.sumOf { it.playMinutes },
            completionHistogram = histogramLabels.mapIndexed { i, label -> LabeledCount(label, histogram[i]) },
            platforms = platforms,
            topPlaytime = playtime,
            platinumTimeline = platinums,
            mostCommonUnearned = mostCommon,
            rarestEarned = rarest,
            historyCoverage = earnings.keys.count { id -> titles.any { it.id == id } } to titles.size,
            longestStreak = longest,
            currentStreak = current,
        )
    }

    private fun activity(
        range: StatsRange,
        earnedAll: List<TrophyRef>,
        titles: List<GameTitle>,
        today: LocalDate,
        zone: ZoneId,
    ): ActivityStats {
        fun dateOf(ref: TrophyRef) = Instant.ofEpochMilli(ref.earnedAt!!).atZone(zone).toLocalDate()

        val firstDate = earnedAll.firstOrNull()?.let(::dateOf) ?: today
        val from = when (range) {
            StatsRange.DAYS_30 -> today.minusDays(29)
            StatsRange.MONTHS_12 -> YearMonth.from(today).minusMonths(11).atDay(1)
            StatsRange.ALL -> minOf(firstDate, today)
        }
        val inRange = earnedAll.filter { val d = dateOf(it); !d.isBefore(from) && !d.isAfter(today) }

        val unit = when (range) {
            StatsRange.DAYS_30 -> BucketUnit.DAY
            StatsRange.MONTHS_12 -> BucketUnit.MONTH
            StatsRange.ALL -> if (ChronoUnit.MONTHS.between(YearMonth.from(from), YearMonth.from(today)) < 36) BucketUnit.MONTH else BucketUnit.YEAR
        }
        fun bucketStart(d: LocalDate): LocalDate = when (unit) {
            BucketUnit.DAY -> d
            BucketUnit.MONTH -> d.withDayOfMonth(1)
            BucketUnit.YEAR -> d.withDayOfYear(1)
        }
        fun next(d: LocalDate): LocalDate = when (unit) {
            BucketUnit.DAY -> d.plusDays(1)
            BucketUnit.MONTH -> d.plusMonths(1)
            BucketUnit.YEAR -> d.plusYears(1)
        }

        val bucketCounts = HashMap<LocalDate, Counts>()
        inRange.forEach { ref ->
            val key = bucketStart(dateOf(ref))
            bucketCounts[key] = (bucketCounts[key] ?: Counts()).plus(ref.grade)
        }
        val timeline = mutableListOf<TimeBucket>()
        var cursor = bucketStart(from)
        while (!cursor.isAfter(today)) {
            timeline += TimeBucket(cursor, unit, bucketCounts[cursor] ?: Counts())
            cursor = next(cursor)
        }

        var running = earnedAll.count { dateOf(it).isBefore(from) }
        val cumulative = timeline.map { bucket ->
            running += bucket.total
            bucket.start to running
        }

        val daily = inRange.groupingBy { dateOf(it) }.eachCount()

        val punch = Array(7) { IntArray(24) }
        inRange.forEach { ref ->
            val t = Instant.ofEpochMilli(ref.earnedAt!!).atZone(zone)
            punch[t.dayOfWeek.value - 1][t.hour]++
        }

        val rarity = RARITY_BUCKETS.map { (label, bounds) ->
            LabeledCount(label, inRange.count { r -> r.rate != null && r.rate >= bounds.first && r.rate < bounds.second })
        }
        val best = daily.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
            ?.let { it.key to it.value }

        return ActivityStats(
            range = range,
            from = from,
            to = today,
            earned = inRange.fold(Counts()) { acc, r -> acc.plus(r.grade) },
            timeline = timeline,
            cumulative = cumulative,
            daily = daily,
            punchCard = punch,
            rarity = rarity,
            bestDay = best,
            activeDays = daily.size,
            gamesTouched = inRange.map { it.gameId }.toSet().size,
            platinums = inRange.filter { it.grade == Grade.PLATINUM }.sortedByDescending { it.earnedAt },
        )
    }

    /** Longest run of consecutive days with a trophy, and the run that is still alive today (or yesterday). */
    fun streaks(days: Set<LocalDate>, today: LocalDate): Pair<Streak, Streak> {
        if (days.isEmpty()) return Streak(0, null, null) to Streak(0, null, null)
        val sorted = days.sorted()
        var best = Streak(1, sorted.first(), sorted.first())
        var runStart = sorted.first()
        var prev = sorted.first()
        for (d in sorted.drop(1)) {
            if (d == prev.plusDays(1)) {
                val len = ChronoUnit.DAYS.between(runStart, d).toInt() + 1
                if (len > best.days) best = Streak(len, runStart, d)
            } else {
                runStart = d
            }
            prev = d
        }
        val anchor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> null
        }
        val current = if (anchor == null) {
            Streak(0, null, null)
        } else {
            var start: LocalDate = anchor
            while (start.minusDays(1) in days) start = start.minusDays(1)
            Streak(ChronoUnit.DAYS.between(start, anchor).toInt() + 1, start, anchor)
        }
        return best to current
    }

    val WEEKDAYS: List<DayOfWeek> = DayOfWeek.entries
}
