package com.trophytracker.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.trophytracker.app.data.SyncStatus
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.NowPlaying
import com.trophytracker.app.data.model.NowPlayingSource
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import com.trophytracker.app.data.model.TrophyItem
import com.trophytracker.app.data.NowPlayingResolver
import com.trophytracker.app.stats.GameInsightsEngine
import com.trophytracker.app.ui.components.Format
import com.trophytracker.app.ui.components.GameCover
import com.trophytracker.app.ui.components.GradeCountsRow
import com.trophytracker.app.ui.components.Meter
import com.trophytracker.app.ui.components.Pill
import com.trophytracker.app.ui.components.ProgressRing
import com.trophytracker.app.ui.components.SectionHeader
import com.trophytracker.app.ui.components.StatTile
import com.trophytracker.app.ui.components.GradeIcon
import com.trophytracker.app.ui.components.TrophyRow
import com.trophytracker.app.ui.components.TrophySheet
import com.trophytracker.app.ui.theme.LocalViz
import java.time.ZoneId

fun tierGrade(tier: Int): Grade = when {
    tier >= 10 -> Grade.PLATINUM
    tier >= 7 -> Grade.GOLD
    tier >= 4 -> Grade.SILVER
    else -> Grade.BRONZE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    snapshot: Snapshot,
    earnings: Map<String, TitleTrophies>,
    definitions: Map<String, TitleDefinitions>,
    status: SyncStatus,
    revealHidden: Boolean,
    onRefresh: () -> Unit,
    onOpenGame: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSignIn: () -> Unit,
    onDismissError: () -> Unit,
    onNeedNames: (Collection<String>) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    now: Long = System.currentTimeMillis(),
) {
    val zone = ZoneId.systemDefault()
    val recent = remember(earnings) {
        earnings.values.flatMap { list -> list.trophies.filter { it.earned && it.earnedAt != null }.map { list.titleId to it } }
            .sortedByDescending { it.second.earnedAt }
            .take(8)
    }
    val current = snapshot.nowPlaying?.let { np -> snapshot.title(np.gameId)?.let { np to it } }
    LaunchedEffect(recent, current?.second?.id) {
        onNeedNames(listOfNotNull(current?.second?.id) + recent.map { it.first }.distinct())
    }
    var sheet by remember { mutableStateOf<Pair<String, TrophyItem>?>(null) }

    PullToRefreshBox(
        isRefreshing = status is SyncStatus.Running && (status.total == 0),
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { ProfileHeader(snapshot, now, status is SyncStatus.Running, onRefresh, onOpenSettings) }
            item { StatusBanner(status, onRefresh, onSignIn, onDismissError) }
            item { LevelCard(snapshot) }
            if (current != null) {
                item {
                    NowPlayingCard(
                        nowPlaying = current.first,
                        game = current.second,
                        snapshot = snapshot,
                        progress = earnings[current.second.id],
                        defs = definitions[current.second.id],
                        revealHidden = revealHidden,
                        now = now,
                        zone = zone,
                        onOpen = { onOpenGame(current.second.id) },
                        onTrophy = { sheet = current.second.id to it },
                    )
                }
            }
            item { QuickTiles(snapshot, earnings, now) }
            if (recent.isNotEmpty()) {
                item { SectionHeader("Latest trophies") }
                items(recent, key = { "${it.first}:${it.second.id}" }) { (gameId, state) ->
                    val def = definitions[gameId]?.trophies?.firstOrNull { it.id == state.id }
                    TrophyRow(
                        item = TrophyItem(def, state),
                        revealHidden = true,
                        gameName = snapshot.title(gameId)?.name,
                        onClick = { sheet = gameId to TrophyItem(def, state) },
                    )
                }
            }
            item { SectionHeader("Recently active") }
            item { RecentGamesRow(snapshot.titles.sortedByDescending { it.lastUpdated }.take(12), onOpenGame) }
        }
    }

    sheet?.let { (gameId, item) ->
        val game = snapshot.title(gameId)
        TrophySheet(
            item = item,
            gameName = game?.name.orEmpty(),
            groupName = definitions[gameId]?.groups?.takeIf { it.size > 1 }?.firstOrNull { it.id == item.def?.groupId }?.name,
            revealHidden = revealHidden,
            onDismiss = { sheet = null },
        )
    }
}

@Composable
private fun ProfileHeader(snapshot: Snapshot, now: Long, syncing: Boolean, onRefresh: () -> Unit, onOpenSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GameCover(snapshot.profile.onlineId, snapshot.profile.avatarUrl, size = 44.dp, corner = 22.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(snapshot.profile.onlineId, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (snapshot.isDemo) {
                    Spacer(Modifier.width(8.dp))
                    Pill("DEMO")
                }
            }
            Text(
                if (syncing) "Updating…" else "Updated ${Format.relative(snapshot.syncedAt, now)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRefresh, enabled = !syncing) { Icon(Icons.Outlined.Refresh, contentDescription = "Refresh") }
        IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
    }
}

@Composable
fun StatusBanner(status: SyncStatus, onRetry: () -> Unit, onSignIn: () -> Unit, onDismiss: () -> Unit) {
    when (status) {
        is SyncStatus.Running -> if (status.total > 0) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    "${status.message} · ${status.done} of ${status.total} games",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { status.done / status.total.toFloat() },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                )
            }
        }
        is SyncStatus.Failed -> Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(status.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
            if (status.sessionExpired) {
                TextButton(onClick = onSignIn) { Text("Sign in") }
            } else {
                TextButton(onClick = onRetry) { Text("Retry") }
                TextButton(onClick = onDismiss) { Text("Dismiss") }
            }
        }
        SyncStatus.Idle -> Unit
    }
}

/**
 * Level, tier and trophy totals, centred. The tier medallion breaks out of the panel's top edge and the
 * platinum count out of its bottom edge; a ring in the page colour around each cuts them into the edge.
 */
@Composable
private fun LevelCard(snapshot: Snapshot) {
    val s = snapshot.summary
    val grade = tierGrade(s.tier)
    val medal = 108.dp
    val medalRise = 50.dp // how far the medallion sits above the panel's top edge
    val badgeDrop = 26.dp // how far the platinum badge hangs below the bottom edge
    val description = "Trophy level ${s.level}, ${grade.label} tier, ${s.progress}% of the way to level ${s.level + 1}. " +
        "${s.earned.platinum} platinum, ${s.earned.gold} gold, ${s.earned.silver} silver, ${s.earned.bronze} bronze. " +
        "${s.earned.total} trophies, ${s.earned.points} points."
    Box(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = medalRise, bottom = badgeDrop)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(start = 20.dp, end = 20.dp, top = medal - medalRise + 4.dp, bottom = badgeDrop + 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(Format.int(s.level), fontSize = 60.sp, fontWeight = FontWeight.Bold, lineHeight = 62.sp)
            Text(
                "Trophy level · ${grade.label} tier",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "${s.progress}% of the way to level ${Format.int(s.level + 1)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                listOf(Grade.GOLD, Grade.SILVER, Grade.BRONZE).forEach { g ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        GradeIcon(g, size = 30.dp)
                        Text(Format.int(s.earned[g]), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(g.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "${Format.trophies(s.earned.total)} · ${Format.int(s.earned.points)} points",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TierMedallion(grade, s.progress, medal, Modifier.align(Alignment.TopCenter))
        PlatinumBadge(s.earned.platinum, Modifier.align(Alignment.BottomCenter))
    }
}

/** The tier's trophy inside a ring showing progress to the next level. */
@Composable
private fun TierMedallion(grade: Grade, progress: Int, size: Dp, modifier: Modifier = Modifier) {
    val viz = LocalViz.current
    val page = MaterialTheme.colorScheme.background
    val panel = MaterialTheme.colorScheme.surfaceContainer
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2
            val gap = 5.dp.toPx()
            val stroke = 6.dp.toPx()
            drawCircle(page, radius)
            drawCircle(panel, radius - gap)
            val inset = gap + 3.dp.toPx() + stroke / 2
            val topLeft = Offset(inset, inset)
            val arc = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            drawArc(viz.track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (progress > 0) {
                drawArc(viz.series, -90f, 360f * progress.coerceAtMost(100) / 100f, false, topLeft, arc, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            drawCircle(viz.grade(grade).copy(alpha = 0.16f), radius - inset - stroke / 2 - 3.dp.toPx())
        }
        GradeIcon(grade, size = size * 0.6f, contentDescription = null)
    }
}

/** Total platinums, in a badge that hangs over the panel's bottom edge. */
@Composable
private fun PlatinumBadge(count: Int, modifier: Modifier = Modifier) {
    val viz = LocalViz.current
    Row(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.background)
            .padding(5.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .background(viz.platinum.copy(alpha = 0.16f))
            .border(1.5.dp, viz.platinum, CircleShape)
            .padding(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeIcon(Grade.PLATINUM, size = 34.dp, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(Format.int(count), fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp)
        Spacer(Modifier.width(6.dp))
        Text(
            if (count == 1) "Platinum" else "Platinums",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NowPlayingCard(
    nowPlaying: NowPlaying,
    game: GameTitle,
    snapshot: Snapshot,
    progress: TitleTrophies?,
    defs: TitleDefinitions?,
    revealHidden: Boolean,
    now: Long,
    zone: ZoneId,
    onOpen: () -> Unit,
    onTrophy: (TrophyItem) -> Unit,
) {
    val viz = LocalViz.current
    val insights = remember(game, progress, defs) { GameInsightsEngine.compute(game, progress, defs, now, zone) }
    val played = remember(game.id, snapshot) { NowPlayingResolver.playedFor(game.id, snapshot) }
    val platform = snapshot.presence?.platform ?: game.platforms.firstOrNull()
    val label = when (nowPlaying.source) {
        NowPlayingSource.PLAYING_NOW -> "Playing now" + (platform?.let { " on $it" } ?: "")
        NowPlayingSource.PINNED -> "Pinned game"
        NowPlayingSource.LAST_PLAYED -> "Last played ${Format.relative(nowPlaying.since, now)}"
        NowPlayingSource.LATEST_TROPHY -> "Latest trophy ${Format.relative(nowPlaying.since, now)}"
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onOpen)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (nowPlaying.source) {
                NowPlayingSource.PLAYING_NOW -> Box(Modifier.size(8.dp).clip(CircleShape).background(viz.good))
                NowPlayingSource.PINNED -> Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Unit
            }
            if (nowPlaying.source == NowPlayingSource.PLAYING_NOW || nowPlaying.source == NowPlayingSource.PINNED) Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameCover(game.name, game.iconUrl, size = 76.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(game.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    "${game.earned.total} of ${game.defined.total} trophies · ${game.platformLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            ProgressRing(game.progress, size = 68.dp)
        }
        Spacer(Modifier.height(12.dp))
        GradeCountsRow(game.earned, defined = game.defined, compact = true)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Play time", played?.let { Format.hours(it.playMinutes) } ?: "–", Modifier.weight(1f))
            StatTile("Earned today", Format.int(insights.earnedToday), Modifier.weight(1f))
            StatTile(
                "Platinum",
                when {
                    !game.hasPlatinum -> "None"
                    insights.platinumEarned -> "Earned"
                    else -> Format.rate(insights.platinumRate)
                },
                Modifier.weight(1f),
                caption = if (game.hasPlatinum && !insights.platinumEarned && insights.platinumRate != null) "of players" else null,
            )
        }
        if (insights.nextUp.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Up next", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "In-progress trophies first, then the ones most players have",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            insights.nextUp.take(3).forEach { item ->
                TrophyRow(item, revealHidden = revealHidden, onClick = { onTrophy(item) })
            }
        }
        Spacer(Modifier.height(6.dp))
        FilledTonalButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
            Text("All ${game.defined.total} trophies and game stats")
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun QuickTiles(snapshot: Snapshot, earnings: Map<String, TitleTrophies>, now: Long) {
    val weekAgo = now - 7L * 24 * 3600 * 1000
    val thisWeek = remember(earnings, now / 3_600_000) {
        earnings.values.sumOf { list -> list.trophies.count { it.earned && (it.earnedAt ?: 0) >= weekAgo } }
    }
    val titles = snapshot.titles
    val completed = titles.count { it.isComplete }
    val avg = if (titles.isEmpty()) 0.0 else titles.sumOf { it.progress }.toDouble() / titles.size
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Platinums", Format.int(snapshot.summary.earned.platinum), Modifier.weight(1f), caption = "$completed games at 100%")
            StatTile("Games", Format.int(titles.size), Modifier.weight(1f), caption = "${Format.percent(avg)} average completion")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Last 7 days", Format.int(thisWeek), Modifier.weight(1f), caption = "trophies earned")
            StatTile(
                "Play time",
                Format.hours(snapshot.played.sumOf { it.playMinutes }),
                Modifier.weight(1f),
                caption = "PS4 and PS5 games",
            )
        }
    }
}

@Composable
private fun RecentGamesRow(games: List<GameTitle>, onOpenGame: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(games, key = { it.id }) { game ->
            Column(
                Modifier
                    .width(112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenGame(game.id) },
            ) {
                GameCover(game.name, game.iconUrl, size = 112.dp, corner = 14.dp)
                Spacer(Modifier.height(6.dp))
                Text(game.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Meter(game.progress / 100f, Modifier.weight(1f), height = 5.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("${game.progress}%", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
