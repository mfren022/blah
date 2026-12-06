package com.trophytracker.app.data

import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.EarnedTrophy
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.GroupDef
import com.trophytracker.app.data.model.NowPlaying
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.PlayedGame
import com.trophytracker.app.data.model.Presence
import com.trophytracker.app.data.model.Profile
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophyDef
import com.trophytracker.app.data.model.TrophySummary
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * A made-up account with fictional games, so the app can be explored without signing in.
 * Deterministic for a given [now], and every date is relative to it so the demo always looks current.
 */
object DemoData {
    private const val DAY = 24L * 3600 * 1000

    private data class Spec(
        val name: String,
        val platform: String,
        val platinum: Boolean,
        val size: Int,
        /** Fraction of trophies earned, 0..1 (1 = platinum earned / complete). */
        val completion: Double,
        /** How many days ago the user started and last played it. */
        val startedDaysAgo: Int,
        val lastDaysAgo: Int,
        val dlc: Int = 0,
        val playHours: Int = 0,
    )

    private val specs = listOf(
        Spec("Starfall Odyssey", "PS5", true, 52, 0.46, 24, 0, dlc = 1, playHours = 41),
        Spec("Neon Drift Racing", "PS5", true, 38, 1.0, 70, 9, playHours = 36),
        Spec("Ashen Crown", "PS5", true, 44, 0.71, 160, 12, dlc = 2, playHours = 88),
        Spec("Tidebound", "PS5", true, 30, 1.0, 130, 95, playHours = 22),
        Spec("Kingdom of Gears", "PS5", true, 47, 0.38, 210, 40, playHours = 31),
        Spec("Echoes of Ember", "PS5", true, 41, 1.0, 260, 190, dlc = 1, playHours = 54),
        Spec("Hollow Lantern", "PS5", false, 18, 1.0, 300, 280, playHours = 9),
        Spec("Skyline Couriers", "PS5", true, 35, 0.57, 330, 300, playHours = 19),
        Spec("Frostpeak Rescue", "PS5", true, 29, 1.0, 380, 350, playHours = 17),
        Spec("Blade of the Wandering Moon", "PS5", true, 50, 0.84, 420, 365, dlc = 1, playHours = 97),
        Spec("Circuit Breakers", "PS4", true, 40, 0.22, 450, 440, playHours = 7),
        Spec("Deep Fathom", "PS4", true, 36, 1.0, 520, 470, playHours = 28),
        Spec("Velvet Heist", "PS4", true, 45, 0.64, 560, 540, playHours = 25),
        Spec("Orbital Gardeners", "PS5", false, 22, 0.5, 600, 590, playHours = 6),
        Spec("Last Light Protocol", "PS4", true, 51, 1.0, 680, 610, dlc = 1, playHours = 63),
        Spec("Dune Runners", "PS4", true, 33, 0.3, 700, 690, playHours = 8),
        Spec("Mythic Tavern", "PS4", true, 40, 1.0, 760, 720, playHours = 44),
        Spec("Gravity Golf", "PS4", false, 20, 0.9, 790, 770, playHours = 5),
        Spec("Shadow Cartographer", "PS4", true, 48, 0.12, 820, 815, playHours = 4),
        Spec("Crimson Harbor", "PS4", true, 42, 1.0, 900, 850, playHours = 39),
        Spec("Lumen Labyrinth", "PS4", true, 34, 0.76, 950, 930, playHours = 15),
        Spec("Thunderhoof Ranch", "PS4", true, 39, 0.05, 980, 979, playHours = 2),
        Spec("Paper Knights", "PS4", true, 31, 1.0, 1050, 1010, playHours = 21),
        Spec("Sunken Choir", "PS4", false, 15, 1.0, 1100, 1090, playHours = 6),
        Spec("Rogue Satellite", "PS4", true, 46, 0.48, 1150, 1120, playHours = 18),
        Spec("Monsoon Market", "PS4", true, 37, 1.0, 1220, 1170, playHours = 26),
        Spec("Clockwork Bloom", "PS4", true, 43, 0.67, 1260, 1240, playHours = 16),
        Spec("Glacier Express", "PS4", true, 28, 0.18, 1300, 1295, playHours = 3),
        Spec("Wild Signal", "PS4", true, 40, 1.0, 1350, 1320, playHours = 31),
        Spec("Moonlit Arcade", "PS4", false, 25, 0.8, 1380, 1370, playHours = 7),
        Spec("Brightforge", "PS4", true, 49, 0.41, 1420, 1400, playHours = 20),
        Spec("Quiet Meadow", "PS4", true, 24, 1.0, 1460, 1440, playHours = 12),
        Spec("Overclock Avenue", "PS3", true, 45, 0.53, 1520, 1500),
        Spec("Salt & Steel", "PS3", true, 50, 1.0, 1580, 1540),
        Spec("Vanguard Zero", "PS3", true, 47, 0.27, 1620, 1610),
        Spec("Nightjar Lighthouse", "Vita", true, 32, 1.0, 1660, 1630),
        Spec("Ember Isle Kart", "Vita", false, 20, 0.6, 1700, 1690),
        Spec("Harbor Lights", "PS3", true, 41, 0.1, 1730, 1729),
        Spec("Polar Post", "Vita", true, 30, 0.83, 1760, 1745),
        Spec("Riftwalkers", "PS5", true, 44, 0.0, 3, 3, playHours = 1),
        Spec("Cobalt Canyon", "PS4", true, 38, 0.0, 1000, 1000),
    )

    private val adjectives = listOf(
        "Silent", "Golden", "Restless", "Hidden", "Burning", "Frozen", "Endless", "Brave", "Hollow", "Lucky",
        "Crimson", "Shattered", "Wandering", "Iron", "Midnight", "Radiant", "Swift", "Ancient", "Final", "Stubborn",
    )
    private val nouns = listOf(
        "Path", "Storm", "Crown", "Engine", "Harbor", "Lantern", "Signal", "Garden", "Voyage", "Echo",
        "Summit", "Archive", "Ember", "Circuit", "Tide", "Compass", "Relic", "Orbit", "Forge", "Chorus",
    )
    private val verbs = listOf(
        "Master", "Outrun", "Discover", "Rebuild", "Defeat", "Collect", "Chart", "Survive", "Restore", "Uncover",
        "Conquer", "Befriend", "Escape", "Upgrade", "Protect",
    )
    private val details = listOf(
        "Complete chapter %d.", "Find all %d hidden relics.", "Win %d races without a scratch.",
        "Defeat %d elite enemies.", "Reach level %d.", "Craft %d items.", "Finish the game on Hard difficulty.",
        "Complete every side quest.", "Earn a gold medal in %d challenges.", "Discover %d secret areas.",
        "Unlock every ability.", "Survive for %d minutes in Endless mode.", "Help %d travellers.",
    )

    fun generate(now: Long): DataBundle {
        val rnd = Random(2026)
        val titles = mutableListOf<GameTitle>()
        val earnings = mutableMapOf<String, TitleTrophies>()
        val defs = mutableListOf<TitleDefinitions>()
        val played = mutableListOf<PlayedGame>()
        val idMap = mutableMapOf<String, String>()

        specs.forEachIndexed { index, spec ->
            val id = "NPWR%05d_00".format(10000 + index * 137)
            val service = if (spec.platform == "PS5") "trophy2" else "trophy"
            val trophyDefs = buildDefs(spec, rnd)
            val groups = buildList {
                add(GroupDef("default", "Base game", null, trophyDefs.filter { it.groupId == "default" }.countsOf()))
                repeat(spec.dlc) { d ->
                    val gid = "%03d".format(d + 1)
                    add(GroupDef(gid, "${adjectives[rnd.nextInt(adjectives.size)]} ${nouns[rnd.nextInt(nouns.size)]} (DLC)", null, trophyDefs.filter { it.groupId == gid }.countsOf()))
                }
            }
            val states = buildStates(spec, trophyDefs, now, rnd)
            val lastUpdated = states.mapNotNull { it.earnedAt }.maxOrNull() ?: (now - spec.lastDaysAgo * DAY)
            val defined = trophyDefs.countsOf()
            val earnedCounts = states.filter { it.earned }.fold(Counts()) { acc, t -> acc.plus(t.grade) }
            val baseDefs = trophyDefs.filter { it.groupId == "default" }
            val baseEarned = states.filter { s -> s.earned && baseDefs.any { it.id == s.id } }
            val progress = if (defined.points == 0) 0 else
                (states.filter { it.earned }.sumOf { it.grade.points } * 100.0 / defined.points).toInt()
            titles += GameTitle(
                id = id,
                service = service,
                name = spec.name,
                iconUrl = null,
                platforms = listOf(spec.platform),
                defined = defined,
                earned = earnedCounts,
                progress = if (baseEarned.size == baseDefs.size && earnedCounts.total == defined.total) 100 else min(progress, 99),
                hasGroups = spec.dlc > 0,
                lastUpdated = lastUpdated,
            )
            earnings[id] = TitleTrophies(id, lastUpdated, states)
            defs += TitleDefinitions(id, trophyDefs, groups, fetchedAt = now)

            if (spec.platform == "PS5" || spec.platform == "PS4") {
                val productId = (if (spec.platform == "PS5") "PPSA%05d_00" else "CUSA%05d_00").format(20000 + index * 71)
                idMap[productId] = id
                played += PlayedGame(
                    titleId = productId,
                    name = spec.name,
                    imageUrl = null,
                    category = if (spec.platform == "PS5") "ps5_native_game" else "ps4_game",
                    playCount = max(1, spec.playHours / 2 + rnd.nextInt(4)),
                    firstPlayed = now - spec.startedDaysAgo * DAY - rnd.nextLong(DAY),
                    lastPlayed = if (spec.lastDaysAgo == 0) now - 25 * 60 * 1000 else now - spec.lastDaysAgo * DAY - rnd.nextLong(DAY / 2),
                    playMinutes = spec.playHours * 60L + rnd.nextInt(60),
                )
            }
        }

        val total = titles.fold(Counts()) { acc, t -> acc + t.earned }
        val current = titles.first()
        val snapshot = Snapshot(
            profile = Profile(accountId = "0000000000000000000", onlineId = "DemoPlayer", isPlus = true, aboutMe = "Demo account"),
            summary = TrophySummary(level = levelFor(total.points), progress = 46, tier = tierFor(levelFor(total.points)), earned = total),
            titles = titles.sortedByDescending { it.lastUpdated },
            played = played.sortedByDescending { it.lastPlayed },
            presence = Presence(online = true, platform = "PS5", lastOnline = now, gameTitleId = played.first().titleId, gameName = current.name),
            nowPlaying = NowPlaying(current.id, NowPlayingSource.PLAYING_NOW),
            titleIdMap = idMap,
            syncedAt = now,
            isDemo = true,
        )
        return DataBundle(snapshot, earnings, defs)
    }

    private fun List<TrophyDef>.countsOf() = fold(Counts()) { acc, t -> acc.plus(t.grade) }

    private fun buildDefs(spec: Spec, rnd: Random): List<TrophyDef> {
        val count = spec.size
        val golds = max(1, count / 9)
        val silvers = max(2, count / 4)
        val list = mutableListOf<TrophyDef>()
        var id = 0
        if (spec.platinum) {
            list += TrophyDef(id++, Grade.PLATINUM, "${spec.name.substringBefore(' ')} Legend", "Earn every other trophy in ${spec.name}.")
        }
        val dlcSize = if (spec.dlc > 0) 6 else 0
        val baseCount = count - (if (spec.platinum) 1 else 0) - dlcSize * spec.dlc
        repeat(baseCount) { i ->
            val grade = when {
                i < golds -> Grade.GOLD
                i < golds + silvers -> Grade.SILVER
                else -> Grade.BRONZE
            }
            list += randomDef(id++, grade, "default", rnd, hidden = i % 11 == 5)
        }
        repeat(spec.dlc) { d ->
            val gid = "%03d".format(d + 1)
            repeat(dlcSize) { i ->
                val grade = when (i) { 0 -> Grade.GOLD; 1, 2 -> Grade.SILVER; else -> Grade.BRONZE }
                list += randomDef(id++, grade, gid, rnd, hidden = false)
            }
        }
        return list
    }

    private fun randomDef(id: Int, grade: Grade, group: String, rnd: Random, hidden: Boolean): TrophyDef {
        val name = when (rnd.nextInt(4)) {
            0 -> "${verbs.pick(rnd)} the ${nouns.pick(rnd)}"
            1 -> "${adjectives.pick(rnd)} ${nouns.pick(rnd)}"
            2 -> "${nouns.pick(rnd)} ${listOf("Hunter", "Keeper", "Seeker", "Champion", "Collector").pick(rnd)}"
            else -> "The ${adjectives.pick(rnd)} ${nouns.pick(rnd)}"
        }
        val n = listOf(3, 5, 10, 25, 50, 100).pick(rnd)
        val tracked = id % 7 == 3
        val detail = if (tracked) "Collect $n ${nouns.pick(rnd).lowercase()} shards." else details.pick(rnd).replace("%d", "$n")
        return TrophyDef(id, grade, name, detail, null, group, hidden, target = if (tracked) n.toLong() else null)
    }

    private fun buildStates(spec: Spec, defs: List<TrophyDef>, now: Long, rnd: Random): List<EarnedTrophy> {
        // Commonness: bronze trophies are earned by many players, golds and DLC by few.
        val rates = defs.map { def ->
            val base = when (def.grade) {
                Grade.PLATINUM -> 1.5
                Grade.GOLD -> 9.0
                Grade.SILVER -> 22.0
                Grade.BRONZE -> 45.0
            } * (if (def.groupId != "default") 0.35 else 1.0)
            val r = exp(ln(base) + rnd.nextDouble(-1.0, 0.75)).coerceIn(0.2, 92.0)
            (r * 10).toInt() / 10f
        }
        // Earn the most common trophies first, like real players do.
        val order = defs.indices.filter { defs[it].grade != Grade.PLATINUM }.sortedByDescending { rates[it] + rnd.nextDouble(0.0, 25.0) }
        val earnCount = (order.size * spec.completion).toInt()
        val earnedSet = order.take(earnCount).toSet()
        val complete = spec.completion >= 1.0
        val start = now - spec.startedDaysAgo * DAY
        val end = now - spec.lastDaysAgo * DAY
        val sessions = sessionTimes(start, end, max(1, earnCount / 4), rnd)

        var cursor = 0
        val earnedAt = HashMap<Int, Long>()
        order.take(earnCount).forEach { idx ->
            val session = sessions[min(cursor / 4, sessions.lastIndex)]
            earnedAt[idx] = min(session + (cursor % 4) * (11 * 60 * 1000L) + rnd.nextLong(9 * 60 * 1000L), now - 60_000)
            cursor++
        }
        if (spec.lastDaysAgo == 0 && earnCount > 3) {
            // The current game: a few trophies earned in tonight's session.
            order.take(earnCount).takeLast(3).forEachIndexed { i, idx -> earnedAt[idx] = now - (95 - i * 30) * 60 * 1000L }
        }
        val platinumIdx = defs.indexOfFirst { it.grade == Grade.PLATINUM }
        val platinumAt = (earnedAt.values.maxOrNull() ?: end) + 60_000

        return defs.mapIndexed { i, def ->
            val earned = i in earnedSet || (i == platinumIdx && complete)
            val progressRate = if (!earned && def.target != null) rnd.nextInt(5, 95) else null
            EarnedTrophy(
                id = def.id,
                grade = def.grade,
                earned = earned,
                earnedAt = if (!earned) null else if (i == platinumIdx) platinumAt else earnedAt[i],
                rate = rates[i],
                rare = when {
                    rates[i] < 5 -> 0
                    rates[i] < 15 -> 1
                    rates[i] < 50 -> 2
                    else -> 3
                },
                hidden = def.hidden,
                progress = def.target?.let { t -> if (earned) t else (t * (progressRate ?: 0) / 100) },
                progressRate = if (earned && def.target != null) 100 else progressRate,
                target = def.target,
            )
        }
    }

    /** Evening-heavy play sessions between start and end. */
    private fun sessionTimes(start: Long, end: Long, n: Int, rnd: Random): List<Long> {
        val span = max(DAY, end - start)
        return List(n) {
            val dayStart = start + (span * rnd.nextDouble()).toLong()
            val midnight = dayStart - Math.floorMod(dayStart, DAY)
            val hour = listOf(18, 19, 20, 20, 21, 21, 22, 22, 23, 13, 15, 10, 0).pick(rnd)
            midnight + hour * 3600_000L + rnd.nextLong(3600_000L)
        }.sorted()
    }

    private fun levelFor(points: Int): Int = (points / 95).coerceIn(1, 999)

    private fun tierFor(level: Int): Int = (level / 100 + 1).coerceIn(1, 10)

    private fun <T> List<T>.pick(rnd: Random): T = this[rnd.nextInt(size)]
}
