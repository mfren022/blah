package com.trophytracker.app.stats

import com.trophytracker.app.data.DemoData
import com.trophytracker.app.data.NowPlayingResolver
import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.EarnedTrophy
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.PlayedGame
import com.trophytracker.app.data.model.Presence
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsEngineTest {
    private val zone = ZoneOffset.UTC
    private fun at(date: String, hour: Int = 20) = LocalDate.parse(date).atTime(hour, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at("2026-12-06", 12)

    private fun trophy(id: Int, grade: Grade, date: String?, rate: Float = 50f, hour: Int = 20) =
        EarnedTrophy(id, grade, earned = date != null, earnedAt = date?.let { at(it, hour) }, rate = rate)

    private val titles = listOf(
        GameTitle("A", "trophy2", "Alpha", platforms = listOf("PS5"), defined = Counts(1, 1, 1, 2), earned = Counts(1, 1, 1, 2), progress = 100, lastUpdated = at("2026-12-06")),
        GameTitle("B", "trophy", "Beta", platforms = listOf("PS4"), defined = Counts(0, 1, 0, 2), earned = Counts(0, 0, 0, 1), progress = 20, lastUpdated = at("2025-01-10")),
    )
    private val earnings = mapOf(
        "A" to TitleTrophies("A", 0, listOf(
            trophy(0, Grade.PLATINUM, "2026-12-06", rate = 2.5f),
            trophy(1, Grade.GOLD, "2026-12-05", rate = 8f, hour = 23),
            trophy(2, Grade.SILVER, "2026-12-04", rate = 30f),
            trophy(3, Grade.BRONZE, "2026-12-04", rate = 70f),
            trophy(4, Grade.BRONZE, "2026-11-20", rate = 0.5f),
        )),
        "B" to TitleTrophies("B", 0, listOf(
            trophy(0, Grade.BRONZE, "2025-01-10", rate = 60f),
            trophy(1, Grade.BRONZE, null, rate = 90f),
            trophy(2, Grade.GOLD, null, rate = 4f),
        )),
    )
    private val summary = TrophySummary(100, 50, 2, Counts(1, 1, 1, 3))

    private fun report(range: StatsRange) = StatsEngine.compute(summary, titles, earnings, emptyList(), range, now, zone)

    @Test fun library_numbers() {
        val lib = report(StatsRange.ALL).library
        assertEquals(2, lib.games)
        assertEquals(1, lib.completed)
        assertEquals(60.0, lib.averageCompletion, 0.001)
        assertEquals(6, lib.totalTrophies)
        assertEquals(300 + 90 + 30 + 45, lib.points)
        assertEquals(2, lib.unearned)
        assertEquals(listOf("A" to 0), lib.platinumTimeline.map { it.gameId to it.trophyId })
        // Most-earned missing trophy first; platinums are left out of both lists.
        assertEquals(listOf(1, 2), lib.mostCommonUnearned.map { it.trophyId })
        // Rarest earned covers all time, including Beta's trophy from 2025.
        assertEquals(
            listOf("A" to 4, "A" to 1, "A" to 2, "B" to 0, "A" to 3),
            lib.rarestEarned.map { it.gameId to it.trophyId },
        )
        assertEquals(1, lib.completionHistogram.last().count)
        assertEquals(1, lib.completionHistogram[2].count)
        assertEquals(listOf("PS5", "PS4"), lib.platforms.map { it.platform })
        assertEquals(2 to 2, lib.historyCoverage)
    }

    @Test fun streaks() {
        val lib = report(StatsRange.ALL).library
        assertEquals(3, lib.longestStreak.days)
        assertEquals(LocalDate.parse("2026-12-04"), lib.longestStreak.start)
        assertEquals(3, lib.currentStreak.days)

        val days = setOf(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-02"), LocalDate.parse("2026-12-05"))
        val (longest, current) = StatsEngine.streaks(days, LocalDate.parse("2026-12-06"))
        assertEquals(2, longest.days)
        assertEquals(1, current.days) // yesterday still counts as alive
        val (_, broken) = StatsEngine.streaks(days, LocalDate.parse("2026-12-08"))
        assertEquals(0, broken.days)
    }

    @Test fun last30Days_dailyBuckets() {
        val act = report(StatsRange.DAYS_30).activity
        assertEquals(30, act.timeline.size)
        assertTrue(act.timeline.all { it.unit == BucketUnit.DAY })
        assertEquals(5, act.earned.total)
        assertEquals(2, act.timeline.first { it.start == LocalDate.parse("2026-12-04") }.total)
        assertEquals(LocalDate.parse("2026-12-04") to 2, act.bestDay)
        assertEquals(4, act.activeDays)
        assertEquals(1, act.gamesTouched)
        // Running total starts from everything earned before the window.
        assertEquals(6, act.cumulative.last().second)
        assertEquals(1, act.cumulative.first().second)
        // Saturday 2026-12-05 at 23:00 UTC.
        assertEquals(1, act.punchCard[5][23])
    }

    @Test fun last12Months_monthlyBuckets_andRarity() {
        val act = report(StatsRange.MONTHS_12).activity
        assertEquals(12, act.timeline.size)
        assertEquals(LocalDate.parse("2026-01-01"), act.timeline.first().start)
        assertEquals(4, act.timeline.last().total)
        assertEquals(1, act.timeline[10].total)
        val rarity = act.rarity.associate { it.label to it.count }
        assertEquals(1, rarity["Under 1%"])
        assertEquals(1, rarity["1–5%"])
        assertEquals(1, rarity["5–10%"])
        assertEquals(1, rarity["20–50%"])
        assertEquals(1, rarity["Over 50%"])
    }

    @Test fun allTime_usesMonthsForShortHistory() {
        val act = report(StatsRange.ALL).activity
        assertEquals(LocalDate.parse("2025-01-10"), act.from)
        assertTrue(act.timeline.all { it.unit == BucketUnit.MONTH })
        assertEquals(24, act.timeline.size)
        assertEquals(6, act.timeline.sumOf { it.total })
    }

    @Test fun gameInsights() {
        val ins = GameInsightsEngine.compute(titles[1], earnings["B"], null, now, zone)
        assertEquals(listOf(1, 2), ins.nextUp.map { it.id })
        assertEquals(15, ins.pointsEarned)
        assertEquals(120, ins.pointsTotal)
        val a = GameInsightsEngine.compute(titles[0], earnings["A"], null, now, zone)
        assertEquals(1, a.earnedToday)
        assertEquals(true, a.platinumEarned)
        assertEquals(listOf(1, 3, 4, 5), a.pace.map { it.second })
    }

    @Test fun nowPlaying_resolution() {
        val played = listOf(PlayedGame("PPSA1", "Beta", lastPlayed = at("2026-12-06", 22)))
        val map = mapOf("PPSA1" to "B")
        // Last played beats an older trophy unlock.
        val lp = NowPlayingResolver.resolve(titles, played, null, map, null)!!
        assertEquals("B" to NowPlayingSource.LAST_PLAYED, lp.gameId to lp.source)
        // Presence wins over everything but a pin.
        val presence = Presence(online = true, gameTitleId = "PPSA9", gameName = "Alpha")
        val now = NowPlayingResolver.resolve(titles, played, presence, map, null)!!
        assertEquals("A" to NowPlayingSource.PLAYING_NOW, now.gameId to now.source)
        assertEquals(NowPlayingSource.PINNED, NowPlayingResolver.resolve(titles, played, presence, map, "B")!!.source)
        // No play data: the most recently updated trophy list.
        val latest = NowPlayingResolver.resolve(titles, emptyList(), null, emptyMap(), null)!!
        assertEquals("A" to NowPlayingSource.LATEST_TROPHY, latest.gameId to latest.source)
    }

    @Test fun demoData_producesFullReport() {
        val bundle = DemoData.generate(now)
        val r = StatsEngine.compute(bundle.snapshot.summary, bundle.snapshot.titles, bundle.earnings, bundle.snapshot.played, StatsRange.MONTHS_12, now, zone)
        assertTrue(r.activity.earned.total > 50)
        assertTrue(r.library.platinumTimeline.size >= 10)
        assertTrue(r.library.topPlaytime.isNotEmpty())
    }
}
