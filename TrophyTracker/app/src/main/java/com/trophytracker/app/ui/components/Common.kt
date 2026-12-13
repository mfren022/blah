package com.trophytracker.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.trophytracker.app.data.model.Counts
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.ui.theme.LocalViz

/** Game art from PSN, over a generated cover so there's always something to look at. */
@Composable
fun GameCover(name: String, url: String?, modifier: Modifier = Modifier, size: Dp = 56.dp, corner: Dp = 12.dp) {
    val hue = remember(name) { ((name.hashCode() and 0x7fffffff) % 360).toFloat() }
    val initials = remember(name) {
        name.split(' ', '-', ':').filter { it.isNotBlank() && it[0].isLetterOrDigit() }.take(2)
            .joinToString("") { it.first().uppercase() }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(Color.hsv(hue, 0.55f, 0.55f), Color.hsv((hue + 40) % 360, 0.65f, 0.30f)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.Bold, fontSize = (size.value * 0.32f).sp)
        val sources = remember(url) { imageSources(url) }
        var attempt by remember(url) { mutableIntStateOf(0) }
        sources.getOrNull(attempt)?.let { source ->
            AsyncImage(
                model = source,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = { attempt++ },
            )
        }
    }
}

/**
 * Where to load a PSN image from, in order. PSN still gives some images, avatars especially, as plain
 * http links, which Android blocks by default. So try the https version first, then the original,
 * which res/xml/network_security_config.xml allows for PSN's image hosts only.
 */
internal fun imageSources(url: String?): List<String> {
    val trimmed = url?.trim()
    if (trimmed.isNullOrEmpty()) return emptyList()
    if (!trimmed.startsWith("http://", ignoreCase = true)) return listOf(trimmed)
    return listOf("https://" + trimmed.substring("http://".length), trimmed)
}

/** A single ratio against its whole: filled bar on a lighter track of the same hue. */
@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalViz.current.series, height: Dp = 8.dp) {
    val viz = LocalViz.current
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(viz.track, cornerRadius = r)
        val w = size.width * fraction.coerceIn(0f, 1f)
        if (w > 0f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
    }
}

/** Circular meter for a game's completion. */
@Composable
fun ProgressRing(percent: Int, modifier: Modifier = Modifier, size: Dp = 72.dp, stroke: Dp = 7.dp, label: Boolean = true) {
    val viz = LocalViz.current
    Box(modifier.size(size).semantics { contentDescription = "$percent percent complete" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val arcSize = Size(this.size.width - s, this.size.height - s)
            val topLeft = Offset(s / 2, s / 2)
            drawArc(viz.track, 0f, 360f, false, topLeft, arcSize, style = Stroke(s))
            val sweep = 360f * percent.coerceIn(0, 100) / 100f
            if (sweep > 0) drawArc(viz.series, -90f, sweep, false, topLeft, arcSize, style = Stroke(s, cap = StrokeCap.Round))
        }
        if (label) Text("$percent%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Earned (and optionally defined) counts per grade, each with its trophy glyph. */
@Composable
fun GradeCountsRow(earned: Counts, modifier: Modifier = Modifier, defined: Counts? = null, compact: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Grade.entries.forEach { grade ->
            if (defined != null && defined[grade] == 0) return@forEach
            Row(verticalAlignment = Alignment.CenterVertically) {
                GradeIcon(grade, size = if (compact) 16.dp else 20.dp)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (defined != null) "${earned[grade]}/${defined[grade]}" else Format.int(earned[grade]),
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Label, value, optional caption. Values stay in the text colour. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, caption: String? = null) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.surfaceVariant, textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = textColor,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}
