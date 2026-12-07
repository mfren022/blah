package com.trophytracker.app.ui.stats

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophyItem
import com.trophytracker.app.stats.ActivityStats
import com.trophytracker.app.stats.BucketUnit
import com.trophytracker.app.stats.LibraryStats
import com.trophytracker.app.stats.StatsRange
import com.trophytracker.app.stats.StatsReport
import com.trophytracker.app.stats.TrophyRef
import com.trophytracker.app.ui.components.ChartCard
import com.trophytracker.app.ui.components.ColumnChart
import com.trophytracker.app.ui.components.ColumnDatum
import com.trophytracker.app.ui.components.Format
import com.trophytracker.app.ui.components.GameCover
import com.trophytracker.app.ui.components.HBar
import com.trophytracker.app.ui.components.HBarList
import com.trophytracker.app.ui.components.HeatGrid
import com.trophytracker.app.ui.components.LineChart
import com.trophytracker.app.ui.components.SectionHeader
import com.trophytracker.app.ui.components.Segment
import com.trophytracker.app.ui.components.SegmentedBar
import com.trophytracker.app.ui.components.StatTile
import com.trophytracker.app.ui.components.TableRow
import com.trophytracker.app.ui.components.TrophySheet
import com.trophytracker.app.ui.components.TrophyRow
import com.trophytracker.app.ui.theme.LocalViz
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun StatsScreen(
    report: StatsReport?,
    snapshot: Snapshot,
    earnings: Map<String, TitleTrophies>,
    definitions: Map<String, TitleDefinitions>,
    range: StatsRange,
    revealHidden: Boolean,
    onRange: (StatsRange) -> Unit,
    onOpenGame: (String) -> Unit,
    onNeedNames: (Collection<String>) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    if (report == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val lib = report.library
    val act = report.activity
    LaunchedEffect(lib.mostCommonUnearned, lib.rarestEarned) {
        onNeedNames((lib.mostCommonUnearned.take(TROPHY_LIST_SIZE) + lib.rarestEarned.take(TROPHY_LIST_SIZE)).map { it.gameId }.distinct())
    }
    var sheet by remember { mutableStateOf<Pair<String, TrophyItem>?>(null) }
    fun itemFor(ref: TrophyRef): TrophyItem? {
        val state = earnings[ref.gameId]?.trophies?.firstOrNull { it.id == ref.trophyId } ?: return null
        return TrophyItem(definitions[ref.gameId]?.trophies?.firstOrNull { it.id == ref.trophyId }, state)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Statistics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }

        // ---- Library: all time, not affected by the range filter ----
        item { SectionHeader("Your library · all time") }
        item { LibraryTiles(lib) }
        item { GradeSplitCard("Trophies by grade", "Every trophy you've earned", snapshot.summary.earned.let { listOf(it.platinum, it.gold, it.silver, it.bronze) }) }
        item { CompletionCard(lib) }
        if (lib.platforms.isNotEmpty()) item { PlatformCard(lib) }
        if (lib.topPlaytime.isNotEmpty()) item { PlaytimeCard(lib, onOpenGame) }
        if (lib.mostCommonUnearned.isNotEmpty() || lib.rarestEarned.isNotEmpty()) {
            item {
                TrophyListsCard(lib, snapshot, revealHidden, itemFor = { itemFor(it) }, onOpen = { gameId, item -> sheet = gameId to item })
            }
        }
        if (lib.platinumTimeline.isNotEmpty()) item { PlatinumCard(lib, snapshot, onOpenGame) }

        // ---- Activity: everything below follows the range filter ----
        item { SectionHeader("Activity") }
        item {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                StatsRange.entries.forEachIndexed { i, r ->
                    SegmentedButton(
                        selected = r == range,
                        onClick = { onRange(r) },
                        shape = SegmentedButtonDefaults.itemShape(i, StatsRange.entries.size),
                    ) { Text(r.label) }
                }
            }
        }
        val (synced, total) = lib.historyCoverage
        if (synced < total) {
            item {
                Text(
                    "Trophy history is loaded for $synced of $total games so far; these charts fill in as syncing finishes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { Box(Modifier.alpha(if (act.range == range) 1f else 0.5f)) { ActivityTiles(act) } }
        item { TimelineCard(act) }
        item { CumulativeCard(act) }
        item {
            GradeSplitCard(
                "Grade mix",
                "Trophies earned ${rangePhrase(act.range)}",
                act.earned.let { listOf(it.platinum, it.gold, it.silver, it.bronze) },
            )
        }
        item { CalendarCard(act) }
        item { PunchCardCard(act) }
        item { RarityCard(act) }
    }

    sheet?.let { (gameId, item) ->
        TrophySheet(item, snapshot.title(gameId)?.name.orEmpty(), null, revealHidden) { sheet = null }
    }
}

private fun rangePhrase(range: StatsRange) = when (range) {
    StatsRange.DAYS_30 -> "in the last 30 days"
    StatsRange.MONTHS_12 -> "in the last 12 months"
    StatsRange.ALL -> "all time"
}

@Composable
private fun TilePair(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        a(Modifier.weight(1f))
        b(Modifier.weight(1f))
    }
}

@Composable
private fun LibraryTiles(lib: LibraryStats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TilePair(
            { StatTile("Trophies", Format.compact(lib.totalTrophies), it, caption = "${Format.int(lib.points)} points") },
            { StatTile("Platinums", Format.int(lib.platinums), it, caption = "${lib.completed} games at 100%") },
        )
        TilePair(
            { StatTile("Average completion", Format.percent(lib.averageCompletion), it, caption = "across ${lib.games} games") },
            { StatTile("Play time", Format.hours(lib.playMinutes), it, caption = "PS4 and PS5 games") },
        )
        TilePair(
            {
                StatTile(
                    "Longest streak", Format.days(lib.longestStreak.days), it,
                    caption = lib.longestStreak.end?.let { e -> "ended ${Format.date(e)}" } ?: "days in a row with a trophy",
                )
            },
            { StatTile("Current streak", Format.days(lib.currentStreak.days), it, caption = if (lib.currentStreak.days > 0) "keep it going" else "earn one today") },
        )
        TilePair(
            { StatTile("Unearned", Format.compact(lib.unearned), it, caption = "trophies left in your games") },
            { StatTile("Games started", Format.int(lib.gamesStarted), it, caption = "of ${lib.games} on your list") },
        )
    }
}

@Composable
private fun GradeSplitCard(title: String, subtitle: String, values: List<Int>) {
    val viz = LocalViz.current
    val grades = Grade.entries
    ChartCard(title, subtitle = subtitle, table = grades.mapIndexed { i, g -> TableRow(g.label, Format.int(values[i])) }) {
        if (values.sum() == 0) {
            Text("No trophies in this period.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            SegmentedBar(grades.mapIndexed { i, g -> Segment(g.label, values[i], viz.grade(g)) })
        }
    }
}

@Composable
private fun CompletionCard(lib: LibraryStats) {
    ChartCard(
        "Completion spread",
        subtitle = "How many games sit at each completion level",
        table = lib.completionHistogram.map { TableRow(it.label, Format.int(it.count)) },
    ) {
        ColumnChart(
            lib.completionHistogram.mapIndexed { i, b ->
                ColumnDatum(
                    value = b.count.toFloat(),
                    axisLabel = when (i) { 0 -> "0%"; 5 -> "50%"; 10 -> "100%"; else -> null },
                    readout = "${b.label}: ${b.count} ${if (b.count == 1) "game" else "games"}",
                )
            },
        )
    }
}

@Composable
private fun PlatformCard(lib: LibraryStats) {
    ChartCard(
        "Trophies by platform",
        subtitle = "Earned trophies, with the number of games",
        table = lib.platforms.map { TableRow("${it.platform} (${it.games} games)", Format.int(it.trophies)) },
    ) {
        HBarList(lib.platforms.map { HBar("${it.platform} · ${it.games} ${if (it.games == 1) "game" else "games"}", it.trophies.toFloat(), Format.int(it.trophies)) })
    }
}

@Composable
private fun PlaytimeCard(lib: LibraryStats, onOpenGame: (String) -> Unit) {
    ChartCard(
        "Most played",
        subtitle = "Hours played, PS4 and PS5 games",
        table = lib.topPlaytime.map { TableRow(it.name, Format.hours(it.minutes)) },
    ) {
        HBarList(
            lib.topPlaytime.map { e ->
                HBar(e.name, e.minutes.toFloat(), Format.hours(e.minutes), onClick = e.gameId?.let { id -> { onOpenGame(id) } })
            },
        )
    }
}

private const val TROPHY_LIST_SIZE = 6

private enum class TrophyListTab(val label: String, val subtitle: String, val empty: String) {
    MOST_COMMON("Most common", "Trophies you haven't earned yet that the most players have", "No unearned trophies to show."),
    RAREST("Rarest", "Trophies you've earned that the fewest players have", "No earned trophies to show yet."),
}

/** Most common unearned and rarest earned trophies, all time, as two tabs in one card. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrophyListsCard(
    lib: LibraryStats,
    snapshot: Snapshot,
    revealHidden: Boolean,
    itemFor: (TrophyRef) -> TrophyItem?,
    onOpen: (gameId: String, item: TrophyItem) -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(TrophyListTab.MOST_COMMON) }
    val refs = when (tab) {
        TrophyListTab.MOST_COMMON -> lib.mostCommonUnearned
        TrophyListTab.RAREST -> lib.rarestEarned
    }
    val rows = refs.mapNotNull { ref -> itemFor(ref)?.let { ref to it } }.take(TROPHY_LIST_SIZE)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(bottom = 16.dp)
            .animateContentSize(),
    ) {
        SecondaryTabRow(selectedTabIndex = tab.ordinal, containerColor = Color.Transparent) {
            TrophyListTab.entries.forEach { t ->
                Tab(
                    selected = t == tab,
                    onClick = { tab = t },
                    text = { Text(t.label, fontWeight = if (t == tab) FontWeight.SemiBold else FontWeight.Normal) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(tab.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            if (rows.isEmpty()) {
                Text(tab.empty, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
            }
            rows.forEach { (ref, item) ->
                TrophyRow(
                    item,
                    revealHidden = revealHidden,
                    gameName = snapshot.title(ref.gameId)?.name,
                    onClick = { onOpen(ref.gameId, item) },
                )
            }
        }
    }
}

@Composable
private fun PlatinumCard(lib: LibraryStats, snapshot: Snapshot, onOpenGame: (String) -> Unit) {
    ChartCard("Platinum collection", subtitle = "${lib.platinumTimeline.size} platinums, newest first") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lib.platinumTimeline.take(10).forEach { ref ->
                val game = snapshot.title(ref.gameId) ?: return@forEach
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpenGame(game.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GameCover(game.name, game.iconUrl, size = 40.dp, corner = 10.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(game.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            ref.earnedAt?.let { Format.date(it) }.orEmpty() + (ref.rate?.let { " · ${Format.rate(it)} of players" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (lib.platinumTimeline.size > 10) {
                Text("+ ${lib.platinumTimeline.size - 10} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ActivityTiles(act: ActivityStats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TilePair(
            { StatTile("Trophies earned", Format.int(act.earned.total), it, caption = "${Format.int(act.earned.points)} points") },
            { StatTile("Games played", Format.int(act.gamesTouched), it, caption = "with new trophies") },
        )
        TilePair(
            { StatTile("Active days", Format.int(act.activeDays), it, caption = "days with a trophy") },
            {
                StatTile(
                    "Best day", act.bestDay?.let { b -> Format.int(b.second) } ?: "–", it,
                    caption = act.bestDay?.let { b -> Format.date(b.first) } ?: "no trophies yet",
                )
            },
        )
    }
}

private fun bucketLabel(start: LocalDate, unit: BucketUnit): String = when (unit) {
    BucketUnit.DAY -> Format.date(start)
    BucketUnit.MONTH -> Format.monthYear(start)
    BucketUnit.YEAR -> start.year.toString()
}

@Composable
private fun TimelineCard(act: ActivityStats) {
    val buckets = act.timeline
    val unit = buckets.firstOrNull()?.unit ?: BucketUnit.MONTH
    val per = when (unit) { BucketUnit.DAY -> "day"; BucketUnit.MONTH -> "month"; BucketUnit.YEAR -> "year" }
    ChartCard(
        "Trophies per $per",
        subtitle = rangePhrase(act.range).replaceFirstChar { it.uppercase() },
        table = buckets.reversed().map { TableRow(bucketLabel(it.start, it.unit), Format.int(it.total)) },
    ) {
        ColumnChart(
            buckets.mapIndexed { i, b ->
                val axis = when (unit) {
                    BucketUnit.DAY -> if (i % 7 == 0) Format.dayMonth(b.start) else null
                    BucketUnit.MONTH -> when {
                        buckets.size <= 12 -> if (i % 2 == 0) Format.monthShort(b.start) else null
                        b.start.monthValue == 1 || i == 0 -> b.start.year.toString()
                        else -> null
                    }
                    BucketUnit.YEAR -> if (buckets.size <= 8 || i % 2 == 0) b.start.year.toString() else null
                }
                val c = b.counts
                ColumnDatum(
                    value = b.total.toFloat(),
                    axisLabel = axis,
                    readout = "${bucketLabel(b.start, b.unit)}: ${Format.trophies(b.total)}" +
                        if (b.total > 0) " (${c.platinum}P ${c.gold}G ${c.silver}S ${c.bronze}B)" else "",
                )
            },
        )
    }
}

@Composable
private fun CumulativeCard(act: ActivityStats) {
    val points = act.cumulative
    if (points.size < 2) return
    val unit = act.timeline.firstOrNull()?.unit ?: BucketUnit.MONTH
    ChartCard(
        "Total trophies",
        subtitle = "Running total at the end of each ${if (unit == BucketUnit.DAY) "day" else if (unit == BucketUnit.MONTH) "month" else "year"}",
        table = points.reversed().map { (d, n) -> TableRow(bucketLabel(d, unit), Format.int(n)) },
    ) {
        LineChart(
            values = points.map { it.second.toFloat() },
            xLabels = mapOf(0 to bucketLabel(points.first().first, unit)),
            readouts = points.map { (d, n) -> "${bucketLabel(d, unit)}: ${Format.int(n)} trophies in total" },
        )
    }
}

@Composable
private fun CalendarCard(act: ActivityStats) {
    val today = act.to
    val earliest = maxOf(act.from, today.minusWeeks(52))
    val start = earliest.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weeks = (ChronoUnit.WEEKS.between(start, today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) + 1).toInt()
    fun dateAt(c: Int, r: Int) = start.plusDays(c * 7L + r)
    val monthLabels = mutableMapOf<Int, String>()
    var lastMonth = -1
    var lastLabel = -10
    for (c in 0 until weeks) {
        val d = dateAt(c, 3) // Thursday: the month most of the week belongs to
        if (d.monthValue != lastMonth && c - lastLabel >= 3) {
            monthLabels[c] = Format.monthShort(d)
            lastLabel = c
        }
        lastMonth = d.monthValue
    }
    val dayNames = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    ChartCard(
        "Activity calendar",
        subtitle = if (act.range == StatsRange.DAYS_30) "Trophies per day" else "Trophies per day, last ${weeks} weeks",
        table = act.daily.entries.sortedByDescending { it.key }.take(60).map { TableRow(Format.date(it.key), Format.int(it.value)) },
    ) {
        HeatGrid(
            columns = weeks,
            rows = 7,
            value = { c, r ->
                val d = dateAt(c, r)
                if (d.isAfter(today) || d.isBefore(earliest)) null else act.daily[d] ?: 0
            },
            readout = { c, r -> val d = dateAt(c, r); "${Format.date(d)}: ${Format.trophies(act.daily[d] ?: 0)}" },
            rowLabels = listOf(dayNames[0], null, dayNames[2], null, dayNames[4], null, null),
            columnLabels = monthLabels,
            maxCell = if (weeks <= 6) 34.dp else 22.dp,
        )
    }
}

@Composable
private fun PunchCardCard(act: ActivityStats) {
    val dayNames = DayOfWeek.entries.map { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    val byDay = act.punchCard.map { it.sum() }
    val byHour = (0 until 24).map { h -> act.punchCard.sumOf { it[h] } }
    val topDay = byDay.indices.maxByOrNull { byDay[it] }
    val topHour = byHour.indices.maxByOrNull { byHour[it] }
    ChartCard(
        "When you earn trophies",
        subtitle = if (act.earned.total > 0 && topDay != null && topHour != null) {
            "Busiest: ${DayOfWeek.of(topDay + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())}s around ${"%02d:00".format(topHour)}"
        } else {
            "Weekday by hour of day"
        },
        table = dayNames.mapIndexed { i, d -> TableRow(d, Format.int(byDay[i])) } +
            byHour.mapIndexed { h, n -> TableRow("%02d:00–%02d:59".format(h, h), Format.int(n)) },
    ) {
        HeatGrid(
            columns = 24,
            rows = 7,
            value = { c, r -> act.punchCard[r][c] },
            readout = { c, r -> "${dayNames[r]} %02d:00–%02d:59: ${Format.trophies(act.punchCard[r][c])}".format(c, c) },
            rowLabels = dayNames,
            columnLabels = mapOf(0 to "0h", 6 to "6h", 12 to "12h", 18 to "18h"),
        )
    }
}

@Composable
private fun RarityCard(act: ActivityStats) {
    val total = act.rarity.sumOf { it.count }
    ChartCard(
        "How rare are your trophies?",
        subtitle = "Share of players who also earned each one",
        table = act.rarity.map { TableRow(it.label, Format.int(it.count)) },
    ) {
        if (total == 0) {
            Text("No trophies with rarity data in this period.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            HBarList(act.rarity.map { HBar("${it.label} of players", it.count.toFloat(), Format.int(it.count)) })
        }
    }
}
