package com.trophytracker.app.ui.game

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.NowPlayingResolver
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophyItem
import com.trophytracker.app.stats.GameInsights
import com.trophytracker.app.stats.GameInsightsEngine
import com.trophytracker.app.ui.components.ChartCard
import com.trophytracker.app.ui.components.Format
import com.trophytracker.app.ui.components.GameCover
import com.trophytracker.app.ui.components.GradeCountsRow
import com.trophytracker.app.ui.components.HBar
import com.trophytracker.app.ui.components.HBarList
import com.trophytracker.app.ui.components.LineChart
import com.trophytracker.app.ui.components.dateTicks
import com.trophytracker.app.ui.components.Pill
import com.trophytracker.app.ui.components.ProgressRing
import com.trophytracker.app.ui.components.SectionHeader
import com.trophytracker.app.ui.components.StatTile
import com.trophytracker.app.ui.components.TableRow
import com.trophytracker.app.ui.components.TrophyRow
import com.trophytracker.app.ui.components.TrophySheet
import com.trophytracker.app.ui.components.openGuideSearch
import com.trophytracker.app.ui.theme.LocalViz
import java.time.ZoneId

private enum class TrophyFilter(val label: String) { ALL("All"), UNEARNED("Not earned"), EARNED("Earned") }
private enum class TrophySort(val label: String) { DEFAULT("Game order"), EASIEST("Most common"), RAREST("Rarest"), RECENT("Recently earned") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    game: GameTitle,
    snapshot: Snapshot,
    progress: TitleTrophies?,
    defs: TitleDefinitions?,
    revealHidden: Boolean,
    isPinned: Boolean,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onRefresh: () -> Unit,
    now: Long = System.currentTimeMillis(),
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val insights = remember(game, progress, defs) { GameInsightsEngine.compute(game, progress, defs, now, zone) }
    val played = remember(game.id, snapshot) { NowPlayingResolver.playedFor(game.id, snapshot) }
    val isPlayingNow = snapshot.nowPlaying?.gameId == game.id && snapshot.nowPlaying.source == NowPlayingSource.PLAYING_NOW
    var filter by rememberSaveable { mutableStateOf(TrophyFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(TrophySort.DEFAULT) }
    var sheet by remember { mutableStateOf<TrophyItem?>(null) }
    val groupNames = defs?.groups?.takeIf { it.size > 1 }?.associate { it.id to it.name }.orEmpty()

    val list = remember(insights, filter, sort) {
        insights.items
            .filter {
                when (filter) {
                    TrophyFilter.ALL -> true
                    TrophyFilter.EARNED -> it.state.earned
                    TrophyFilter.UNEARNED -> !it.state.earned
                }
            }
            .let { items ->
                when (sort) {
                    TrophySort.DEFAULT -> items
                    TrophySort.EASIEST -> items.sortedByDescending { it.state.rate ?: -1f }
                    TrophySort.RAREST -> items.sortedBy { it.state.rate ?: 101f }
                    TrophySort.RECENT -> items.sortedByDescending { it.state.earnedAt ?: 0L }
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(game.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } },
                actions = {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (isPinned) "Unpin as current game" else "Pin as current game",
                        )
                    }
                    IconButton(onClick = { openGuideSearch(context, "${game.name} trophy guide") }) {
                        Icon(Icons.Outlined.MenuBook, contentDescription = "Find a trophy guide")
                    }
                    if (!snapshot.isDemo) IconButton(onClick = onRefresh) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(game, insights, isPlayingNow, isPinned) }
            item { Tiles(game, insights, played?.playMinutes, played?.playCount) }
            if (progress == null && defs == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            }
            if (insights.pace.size >= 2) item { PaceCard(insights) }
            if (insights.groups.size > 1) {
                item {
                    ChartCard(
                        "Base game and add-ons",
                        subtitle = "Share of each group's trophies earned",
                        table = insights.groups.map { TableRow(it.group.name, "${it.earned.total}/${it.defined.total} (${it.percent}%)") },
                    ) {
                        HBarList(
                            insights.groups.map { HBar(it.group.name, it.percent.toFloat(), "${it.earned.total}/${it.defined.total}") },
                            maxValue = 100f,
                        )
                    }
                }
            }
            if (insights.nextUp.isNotEmpty()) {
                item { SectionHeader("Up next") }
                item {
                    Text(
                        "In-progress trophies first, then the ones most players have.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(insights.nextUp.take(5), key = { "next-${it.id}" }) { item ->
                    TrophyRow(item, revealHidden, onClick = { sheet = item })
                }
            }
            if (insights.rarestEarned.isNotEmpty()) {
                item { SectionHeader("Your rarest here") }
                items(insights.rarestEarned.take(3), key = { "rare-${it.id}" }) { item ->
                    TrophyRow(item, revealHidden, onClick = { sheet = item })
                }
            }
            item { SectionHeader("All trophies (${insights.items.size})") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TrophyFilter.entries) { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) }) }
                }
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TrophySort.entries) { s -> FilterChip(selected = sort == s, onClick = { sort = s }, label = { Text(s.label) }) }
                }
            }
            items(list, key = { "all-${it.id}" }) { item ->
                TrophyRow(item, revealHidden, onClick = { sheet = item })
            }
        }
    }

    sheet?.let { item ->
        TrophySheet(
            item = item,
            gameName = game.name,
            groupName = groupNames[item.def?.groupId],
            revealHidden = revealHidden,
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun Header(game: GameTitle, insights: GameInsights, isPlayingNow: Boolean, isPinned: Boolean) {
    val viz = LocalViz.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameCover(game.name, game.iconUrl, size = 96.dp, corner = 16.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(game.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    game.platforms.forEach { Pill(it) }
                    if (isPlayingNow) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(viz.good))
                            Spacer(Modifier.width(4.dp))
                            Text("Playing now", style = MaterialTheme.typography.labelSmall)
                        }
                    } else if (isPinned) {
                        Text("Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            ProgressRing(game.progress, size = 76.dp)
        }
        Spacer(Modifier.height(14.dp))
        GradeCountsRow(game.earned, defined = game.defined)
        Spacer(Modifier.height(4.dp))
        Text(
            "${game.earned.total} of ${game.defined.total} trophies · ${Format.int(insights.pointsEarned)} of ${Format.int(insights.pointsTotal)} points",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Tiles(game: GameTitle, insights: GameInsights, playMinutes: Long?, sessions: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Play time", playMinutes?.let { Format.hours(it) } ?: "–", Modifier.weight(1f), caption = sessions?.let { "$it sessions" } ?: "PS4/PS5 only")
            StatTile(
                "Platinum",
                when {
                    !game.hasPlatinum -> "None"
                    insights.platinumEarned -> "Earned"
                    else -> Format.rate(insights.platinumRate)
                },
                Modifier.weight(1f),
                caption = when {
                    !game.hasPlatinum -> "this game has no platinum"
                    insights.platinumRate != null -> "of players have it"
                    else -> null
                },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("First trophy", insights.firstEarned?.let { Format.date(it) } ?: "–", Modifier.weight(1f))
            StatTile("Latest trophy", insights.lastEarned?.let { Format.relative(it) } ?: "–", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Days with trophies", Format.int(insights.activeDays), Modifier.weight(1f))
            StatTile("Earned today", Format.int(insights.earnedToday), Modifier.weight(1f))
        }
    }
}

@Composable
private fun PaceCard(insights: GameInsights) {
    val pace = insights.pace
    ChartCard(
        "Your progress",
        subtitle = "Running total of trophies earned, by date",
        table = pace.map { (day, total) -> TableRow(Format.date(day), Format.int(total)) },
    ) {
        LineChart(
            values = pace.map { it.second.toFloat() },
            xLabels = emptyMap(),
            readouts = pace.map { (day, total) -> "${Format.date(day)}: ${Format.trophies(total)} in total" },
            xs = pace.map { it.first.toEpochDay().toFloat() },
            xTicks = dateTicks(pace.first().first, pace.last().first).map { (day, label) -> day.toEpochDay().toFloat() to label },
            stepped = true,
        )
    }
}
