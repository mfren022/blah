package com.trophytracker.app.ui.games

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.model.GameTitle
import com.trophytracker.app.ui.components.Format
import com.trophytracker.app.ui.components.GameCover
import com.trophytracker.app.ui.components.GradeCountsRow
import com.trophytracker.app.ui.components.Meter
import com.trophytracker.app.ui.components.Pill
import com.trophytracker.app.ui.components.GradeIcon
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
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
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
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                FiltersButton(
                    open = filtersOpen,
                    active = activeFilters(filter, platform).size,
                    onClick = { filtersOpen = !filtersOpen },
                )
            }
        }
        item {
            AnimatedVisibility(visible = filtersOpen, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                FiltersPanel(
                    sort = sort, filter = filter, platform = platform, platforms = platforms,
                    onSort = { sort = it }, onFilter = { filter = it }, onPlatform = { platform = it },
                    onReset = { sort = GameSort.RECENT; filter = GameFilter.ALL; platform = null },
                )
            }
        }
        item {
            val active = activeFilters(filter, platform)
            Row(Modifier.padding(start = 16.dp, end = 8.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (listOf("${shown.size} of ${titles.size} games") + active + "Sorted by ${sort.label}").joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (active.isNotEmpty()) {
                    TextButton(onClick = { filter = GameFilter.ALL; platform = null }) { Text("Clear") }
                }
            }
        }
        items(shown, key = { it.id }) { game -> GameRow(game) { onOpenGame(game.id) } }
    }
}

/** Labels of the filters that narrow the list; sorting isn't counted. */
private fun activeFilters(filter: GameFilter, platform: String?): List<String> =
    listOfNotNull(filter.takeIf { it != GameFilter.ALL }?.label, platform)

/** Opens and closes the filter panel; a badge counts the filters in use. */
@Composable
private fun FiltersButton(open: Boolean, active: Int, onClick: () -> Unit) {
    val highlighted = open || active > 0
    FilledTonalIconButton(
        onClick = onClick,
        colors = if (highlighted) IconButtonDefaults.filledTonalIconButtonColors() else IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .size(56.dp)
            .semantics {
                contentDescription = "Filters"
                stateDescription = buildString {
                    append(if (open) "Open" else "Closed")
                    if (active > 0) append(", $active active")
                }
            },
    ) {
        BadgedBox(badge = { if (active > 0) Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("$active") } }) {
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.Tune, contentDescription = null)
        }
    }
}

/** Sort, status and platform choices, each labelled, with chips that wrap instead of scrolling. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltersPanel(
    sort: GameSort,
    filter: GameFilter,
    platform: String?,
    platforms: List<String>,
    onSort: (GameSort) -> Unit,
    onFilter: (GameFilter) -> Unit,
    onPlatform: (String?) -> Unit,
    onReset: () -> Unit,
) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
    ) {
        @Composable
        fun <T> Group(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { option ->
                    FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Group("Sort by", GameSort.entries, sort, { it.label }, onSort)
        Group("Show", GameFilter.entries, filter, { it.label }, onFilter)
        if (platforms.size > 1) Group("Platform", listOf<String?>(null) + platforms, platform, { it ?: "All" }, onPlatform)
        val changed = sort != GameSort.RECENT || filter != GameFilter.ALL || platform != null
        TextButton(onClick = onReset, enabled = changed, modifier = Modifier.align(Alignment.End)) { Text("Reset") }
    }
}

/** Space between the cover's edges and the top of the title and bottom of the trophy counts. */
private val CoverOvershoot = 4.dp

/**
 * One game in the list. The cover is square and sized from the text beside it, so it runs from just
 * above the title to just below the trophy counts whatever the font size.
 */
@Composable
fun GameRow(game: GameTitle, onClick: () -> Unit) {
    SubcomposeLayout(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
    ) { constraints ->
        val gap = 12.dp.roundToPx()
        val text = subcompose("text") { GameRowText(game) }.single()
        // Every line in the text is a single line, so its height doesn't depend on the width it gets.
        val probeWidth = (constraints.maxWidth - gap - 96.dp.roundToPx()).coerceAtLeast(0)
        val cover = text.minIntrinsicHeight(probeWidth) + 2 * CoverOvershoot.roundToPx()
        val coverPlaceable = subcompose("cover") {
            GameCover(game.name, game.iconUrl, size = cover.toDp(), corner = 14.dp)
        }.single().measure(Constraints.fixed(cover, cover))
        val textPlaceable = text.measure(Constraints(maxWidth = (constraints.maxWidth - gap - cover).coerceAtLeast(0)))
        val height = maxOf(cover, textPlaceable.height)
        layout(constraints.maxWidth, height) {
            coverPlaceable.place(0, (height - cover) / 2)
            textPlaceable.place(cover + gap, (height - textPlaceable.height) / 2)
        }
    }
}

@Composable
private fun GameRowText(game: GameTitle) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(game.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (game.earnedPlatinum) {
                Spacer(Modifier.width(6.dp))
                GradeIcon(Grade.PLATINUM, size = 16.dp)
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
