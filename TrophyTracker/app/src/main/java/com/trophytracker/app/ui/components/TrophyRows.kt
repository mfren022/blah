package com.trophytracker.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.data.model.TrophyItem
import com.trophytracker.app.ui.theme.LocalViz
import java.net.URLEncoder

fun rarityLabel(rare: Int?, rate: Float?): String? {
    val tier = rare ?: rate?.let {
        when {
            it < 5f -> 0
            it < 15f -> 1
            it < 50f -> 2
            else -> 3
        }
    } ?: return null
    return when (tier) {
        0 -> "Ultra rare"
        1 -> "Very rare"
        2 -> "Rare"
        else -> "Common"
    }
}

fun openGuideSearch(context: Context, query: String) {
    val url = "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun TrophyIcon(item: TrophyItem, size: Dp = 44.dp, concealed: Boolean = false) {
    val viz = LocalViz.current
    Box(Modifier.size(size)) {
        Box(
            Modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val url = item.def?.iconUrl
            if (url != null && !concealed) {
                AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(if (item.state.earned) 1f else 0.45f),
                )
            } else {
                GradeIcon(item.grade, size = size * 0.62f, earned = item.state.earned)
            }
        }
        if (item.def?.iconUrl != null && !concealed) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(viz.surface)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) { GradeIcon(item.grade, size = 14.dp) }
        }
    }
}

/**
 * The layout every trophy list row shares:
 * - the grade icon on the left, in colour when earned and greyed out when not;
 * - the row's text in the middle;
 * - the share of players who have the trophy on the right, large and translucent.
 */
@Composable
fun TrophyRowFrame(
    grade: Grade,
    earned: Boolean,
    rate: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeIcon(grade, size = 40.dp, earned = earned, contentDescription = "${grade.label}, ${if (earned) "earned" else "not earned"}")
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), content = content)
        if (rate != null) {
            Spacer(Modifier.width(12.dp))
            val rateText = Format.rate(rate)
            Text(
                rateText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = rateInk(),
                maxLines = 1,
                modifier = Modifier.semantics { contentDescription = "$rateText of players" },
            )
        }
    }
}

/** Translucent white on dark surfaces; the same translucency in black on light ones so it stays readable. */
@Composable
private fun rateInk(): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return (if (dark) Color.White else Color.Black).copy(alpha = 0.6f)
}

/**
 * A trophy in a list. Hidden, unearned trophies keep their name and description covered until tapped
 * (or always shown, if the spoiler setting is on).
 */
@Composable
fun TrophyRow(
    item: TrophyItem,
    revealHidden: Boolean,
    modifier: Modifier = Modifier,
    gameName: String? = null,
    showDetail: Boolean = true,
    onClick: () -> Unit,
) {
    val concealed = item.hidden && !item.state.earned && !revealHidden
    TrophyRowFrame(item.grade, item.state.earned, item.state.rate, onClick, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (concealed) "Hidden trophy" else item.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (item.state.earned) {
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Filled.CheckCircle, contentDescription = "Earned", tint = LocalViz.current.good, modifier = Modifier.size(15.dp))
            }
        }
        val secondary = when {
            gameName != null -> gameName
            concealed -> "Tap to reveal"
            showDetail -> item.def?.detail
            else -> null
        }
        if (!secondary.isNullOrBlank()) {
            Text(
                secondary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val pct = item.state.progressRate
        if (!item.state.earned && pct != null && pct > 0) {
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Meter(pct / 100f, Modifier.weight(1f), height = 5.dp)
                Spacer(Modifier.width(8.dp))
                val target = item.state.target ?: item.def?.target
                Text(
                    if (target != null && item.state.progress != null) "${item.state.progress}/$target" else "$pct%",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

/** Details for one trophy, with a shortcut to search for a guide. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrophySheet(item: TrophyItem, gameName: String, groupName: String?, revealHidden: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var revealed by remember(item.id) { mutableStateOf(revealHidden || !item.hidden || item.state.earned) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TrophyIcon(item, size = 88.dp, concealed = !revealed)
            Spacer(Modifier.height(12.dp))
            Text(
                if (revealed) item.name else "Hidden trophy",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            if (revealed) {
                item.def?.detail?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                OutlinedButton(onClick = { revealed = true }) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reveal (spoiler)")
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Grade", item.grade.label, Modifier.weight(1f), caption = "${item.grade.points} points")
                StatTile(
                    "Earned by", Format.rate(item.state.rate), Modifier.weight(1f),
                    caption = rarityLabel(item.state.rare, item.state.rate) ?: "of players",
                )
            }
            Spacer(Modifier.height(8.dp))
            val earnedAt = item.state.earnedAt
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    "Status",
                    when {
                        item.state.earned -> "Earned"
                        item.state.progressRate != null -> "${item.state.progressRate}%"
                        else -> "Not yet"
                    },
                    Modifier.weight(1f),
                    caption = earnedAt?.let { Format.dateTime(it) }
                        ?: item.state.target?.let { t -> "${item.state.progress ?: 0} of $t" },
                )
                if (groupName != null) StatTile("Part of", groupName, Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { openGuideSearch(context, "$gameName \"${item.name}\" trophy guide") },
                enabled = revealed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Find a guide for this trophy")
            }
        }
    }
}
