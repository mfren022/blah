package com.trophytracker.app.ui.games

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.ui.components.Format
import com.trophytracker.app.ui.components.GameCover
import com.trophytracker.app.ui.components.GradeCountsRow
import com.trophytracker.app.ui.components.Meter
import com.trophytracker.app.ui.components.Pill
import com.trophytracker.app.ui.components.TrophyGlyph
import com.trophytracker.app.data.model.Grade

enum class GameSort(val label: String) { RECENT("Recent"), PROGRESS("Progress"), NAME("A–Z"), CLOSEST("Closest to 100%") }
enum class GameFilter(val label: String) { ALL("All"), IN_PROGRESS("In progress"), COMPLETED("Completed"), PLATINUM("Platinum earned"), NOT_STARTED("Not started") }

@Composable
fun GamesScreen(
    titles: List<GameTitle>,
    onOpenGame: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(GameSort.RECENT) }
    var filter by rememberSaveable { mutableStateOf(GameFilter.ALL) }
    var platform by rememberSaveable { mutableStateOf<String?>(null) }
    val platforms = remember(titles) {
        titles.flatMap { it.platforms }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    }

    val shown = remember(titles, query, sort, filter, platform) {
        titles.asSequence()
            .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .filter { platform == null || platform in it.platforms }
            .filter {
                when (filter) {
                    GameFilter.ALL -> true
                    GameFilter.IN_PROGRESS -> it.earned.total > 0 && !it.isComplete
                    GameFilter.COMPLETED -> it.isComplete
                    GameFilter.PLATINUM -> it.earnedPlatinum
                    GameFilter.NOT_STARTED -> it.earned.total == 0
                }
            }
            .let { seq ->
                when (sort) {
                    GameSort.RECENT -> seq.sortedByDescending { it.lastUpdated }
                    GameSort.PROGRESS -> seq.sortedWith(compareByDescending<GameTitle> { it.progress }.thenByDescending { it.lastUpdated })
                    GameSort.NAME -> seq.sortedBy { it.name.lowercase() }
                    GameSort.CLOSEST -> seq.filter { !it.isComplete && it.earned.total > 0 }.sortedByDescending { it.progress }
                }
            }
            .toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                "Games",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search ${titles.size} games") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, contentDescription = "Clear") }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item {
            ChipRow(GameSort.entries, sort, { it.label }) { sort = it }
        }
        item {
            ChipRow(GameFilter.entries, filter, { it.label }) { filter = it }
        }
        if (platforms.size > 1) {
            item {
                ChipRow(listOf<String?>(null) + platforms, platform, { it ?: "All platforms" }) { platform = it }
            }
        }
        item {
            Text(
                "${shown.size} of ${titles.size} games",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        items(shown, key = { it.id }) { game -> GameRow(game) { onOpenGame(game.id) } }
    }
}

@Composable
private fun <T> ChipRow(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options) { option ->
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
    }
}

@Composable
fun GameRow(game: GameTitle, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GameCover(game.name, game.iconUrl, size = 56.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(game.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (game.earnedPlatinum) {
                    Spacer(Modifier.width(6.dp))
                    TrophyGlyph(Grade.PLATINUM, size = 15.dp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                game.platforms.forEach { Pill(it) }
                Text(
                    Format.relative(game.lastUpdated),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Meter(game.progress / 100f, Modifier.weight(1f), height = 6.dp)
                Spacer(Modifier.width(8.dp))
                Text("${game.progress}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            GradeCountsRow(game.earned, defined = game.defined, compact = true)
        }
    }
}
