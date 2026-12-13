package com.trophytracker.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.TableRows
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trophytracker.app.ui.theme.LocalViz
import com.trophytracker.app.ui.theme.VizColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import java.time.LocalDate
import kotlin.math.abs

/** One row of a chart's table view. */
data class TableRow(val label: String, val value: String)

/**
 * Card around a chart, with a toggle to read the same data as a table, so no value is reachable
 * only by tapping a mark.
 */
@Composable
fun ChartCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    table: List<TableRow>? = null,
    content: @Composable () -> Unit,
) {
    var showTable by rememberSaveable(title) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp)
            .animateContentSize(),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (table != null) {
                IconButton(onClick = { showTable = !showTable }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (showTable) Icons.Outlined.BarChart else Icons.Outlined.TableRows,
                        contentDescription = if (showTable) "Show chart" else "Show as table",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (showTable && table != null) DataTable(table) else content()
    }
}

@Composable
private fun DataTable(rows: List<TableRow>) {
    Column {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Text(row.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(row.value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Legend entry: a swatch shaped like the mark, then the name in text colour. */
@Composable
fun LegendItem(color: Color, label: String, line: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = if (line) 14.dp else 10.dp, height = if (line) 2.dp else 10.dp)
                .clip(RoundedCornerShape(if (line) 1.dp else 3.dp))
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Text line that shows the selected mark's value; doubles as the readout for touch. */
@Composable
private fun Readout(text: String?, hint: String) {
    Text(
        text ?: hint,
        style = MaterialTheme.typography.bodySmall,
        color = if (text != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = if (text != null) FontWeight.SemiBold else FontWeight.Normal,
        modifier = Modifier.padding(top = 8.dp),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

data class ColumnDatum(
    val value: Float,
    /** Shown under the bar; pass null to leave a gap (labels are sparse on purpose). */
    val axisLabel: String?,
    /** Readout when the bar is tapped. */
    val readout: String,
)

private val AxisStyle = TextStyle(fontSize = 10.sp)

/** Single-series column chart: bars grow from one baseline, 4dp rounded data-end, tap a bar to read it. */
@Composable
fun ColumnChart(
    data: List<ColumnDatum>,
    modifier: Modifier = Modifier,
    height: Dp = 170.dp,
    color: Color = LocalViz.current.series,
    hint: String = "Tap a bar for details",
) {
    val viz = LocalViz.current
    val measurer = rememberTextMeasurer()
    var selected by remember(data) { mutableIntStateOf(-1) }
    val maxValue = max(1f, data.maxOfOrNull { it.value } ?: 1f)
    val step = Format.niceStep(maxValue)
    val axisMax = ceil(maxValue / step) * step

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Column chart with ${data.size} bars" }
                .pointerInput(data) {
                    detectTapGestures { pos ->
                        val plotLeft = yAxisWidth(measurer, axisMax).toFloat()
                        val slot = (size.width - plotLeft) / data.size.coerceAtLeast(1)
                        val i = ((pos.x - plotLeft) / slot).toInt()
                        selected = if (i in data.indices && i != selected) i else -1
                    }
                },
        ) {
            if (data.isEmpty()) return@Canvas
            val labelBand = 18.dp.toPx()
            val plotLeft = yAxisWidth(measurer, axisMax).toFloat()
            val plotBottom = size.height - labelBand
            val plotTop = 6.dp.toPx()
            val plotHeight = plotBottom - plotTop
            drawYGrid(measurer, viz, axisMax, step, plotLeft, plotTop, plotBottom)

            val slot = (size.width - plotLeft) / data.size
            val barWidth = min(24.dp.toPx(), slot * 0.72f).coerceAtLeast(2f)
            val gap = 2.dp.toPx()
            data.forEachIndexed { i, d ->
                val cx = plotLeft + slot * i + slot / 2
                val h = plotHeight * (d.value / axisMax)
                val alpha = if (selected == -1 || selected == i) 1f else 0.45f
                if (h > 0f) {
                    drawTopRoundedBar(
                        left = cx - (barWidth - gap) / 2, top = plotBottom - h,
                        width = (barWidth - gap).coerceAtLeast(1.5f), height = h,
                        radius = min(4.dp.toPx(), (barWidth - gap) / 2), color = color.copy(alpha = alpha),
                    )
                }
                d.axisLabel?.let { label ->
                    val layout = measurer.measure(label, AxisStyle.copy(color = viz.textSecondary))
                    val x = (cx - layout.size.width / 2).coerceIn(plotLeft - 4f, size.width - layout.size.width)
                    drawText(layout, topLeft = Offset(x, plotBottom + 4.dp.toPx()))
                }
            }
            drawLine(viz.baseline, Offset(plotLeft, plotBottom), Offset(size.width, plotBottom), strokeWidth = 1.dp.toPx())
        }
        Readout(data.getOrNull(selected)?.readout, hint)
    }
}

private fun yAxisWidth(measurer: TextMeasurer, axisMax: Float): Int =
    measurer.measure(Format.compact(axisMax.roundToInt()), AxisStyle).size.width + 12

private fun DrawScope.drawYGrid(
    measurer: TextMeasurer,
    viz: VizColors,
    axisMax: Float,
    step: Float,
    plotLeft: Float,
    plotTop: Float,
    plotBottom: Float,
    axisMin: Float = 0f,
) {
    val plotHeight = plotBottom - plotTop
    var v = axisMin
    while (v <= axisMax + 0.001f) {
        val y = plotBottom - plotHeight * ((v - axisMin) / (axisMax - axisMin))
        if (v > axisMin) drawLine(viz.grid, Offset(plotLeft, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        val layout = measurer.measure(Format.compact(v.roundToInt()), AxisStyle.copy(color = viz.textSecondary))
        drawText(layout, topLeft = Offset(plotLeft - layout.size.width - 6.dp.toPx(), y - layout.size.height / 2))
        v += step
    }
}

private fun DrawScope.drawTopRoundedBar(left: Float, top: Float, width: Float, height: Float, radius: Float, color: Color) {
    val r = CornerRadius(min(radius, height))
    val path = Path().apply {
        addRoundRect(RoundRect(left, top, left + width, top + height, topLeftCornerRadius = r, topRightCornerRadius = r))
    }
    drawPath(path, color)
}

/**
 * Evenly spaced date ticks across [from]..[to], at most [maxTicks]:
 * - every 1, 2, 3, 7 or 14 days, starting at [from];
 * - every 1, 2, 3 or 6 months, on the 1st;
 * - every 1, 2, 5 or 10 years, on 1 January.
 * The finest step that fits is used.
 */
fun dateTicks(from: LocalDate, to: LocalDate, maxTicks: Int = 5): List<Pair<LocalDate, String>> {
    if (!to.isAfter(from)) return listOf(from to Format.dayMonth(from))
    for (days in listOf(1L, 2L, 3L, 7L, 14L)) {
        val ticks = generateSequence(from) { it.plusDays(days) }.takeWhile { !it.isAfter(to) }.toList()
        if (ticks.size <= maxTicks) return ticks.map { it to Format.dayMonth(it) }
    }
    val spansYears = from.year != to.year
    for (months in listOf(1, 2, 3, 6)) {
        var start = from.withDayOfMonth(1)
        if (start.isBefore(from)) start = start.plusMonths(1)
        while ((start.monthValue - 1) % months != 0) start = start.plusMonths(1)
        val ticks = generateSequence(start) { it.plusMonths(months.toLong()) }.takeWhile { !it.isAfter(to) }.toList()
        if (ticks.size <= maxTicks) return ticks.map { it to if (spansYears) Format.monthShortYear(it) else Format.monthShort(it) }
    }
    var years = 1
    while (true) {
        var start = from.withDayOfYear(1)
        if (start.isBefore(from)) start = start.plusYears(1)
        while (start.year % years != 0) start = start.plusYears(1)
        val ticks = generateSequence(start) { it.plusYears(years.toLong()) }.takeWhile { !it.isAfter(to) }.toList()
        if (ticks.size <= maxTicks) return ticks.map { it to it.year.toString() }
        years = when (years) { 1 -> 2; 2 -> 5; else -> years * 2 }
    }
}

/** Single-series line with an area wash, end dot and end label; drag or tap to move the crosshair. */
@Composable
fun LineChart(
    values: List<Float>,
    xLabels: Map<Int, String>,
    readouts: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 170.dp,
    hint: String = "Drag across the chart for details",
    xs: List<Float>? = null,
    xTicks: List<Pair<Float, String>> = emptyList(),
    stepped: Boolean = false,
) {
    val viz = LocalViz.current
    val measurer = rememberTextMeasurer()
    var selected by remember(values) { mutableIntStateOf(-1) }
    val maxValue = max(1f, values.maxOrNull() ?: 1f)
    val dataMin = values.minOrNull() ?: 0f
    // A running total that barely moves would hug the top of a zero-based axis; zoom in on its range instead.
    val zeroBased = dataMin < maxValue * 0.4f
    val step = Format.niceStep(if (zeroBased) maxValue else max(1f, maxValue - dataMin))
    val minValue = if (zeroBased) 0f else kotlin.math.floor(dataMin / step) * step
    val axisMax = ceil(maxValue / step) * step

    // Where each point sits across the plot, 0..1: by its x value when given (a true time axis), else evenly.
    val xMin = xs?.minOrNull() ?: 0f
    val xMax = xs?.maxOrNull() ?: (values.size - 1).toFloat()
    fun fracOf(x: Float): Float = if (xMax > xMin) (x - xMin) / (xMax - xMin) else 0f
    fun frac(i: Int): Float = fracOf(xs?.getOrNull(i) ?: i.toFloat())

    fun indexAt(x: Float, width: Float, plotLeft: Float, endPad: Float): Int {
        if (values.size <= 1) return 0
        val f = (x - plotLeft) / (width - plotLeft - endPad)
        return values.indices.minBy { abs(frac(it) - f) }
    }

    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = "Line chart" }
                .pointerInput(values) {
                    val plotLeft = yAxisWidth(measurer, axisMax).toFloat()
                    val endPad = 40.dp.toPx()
                    detectTapGestures { selected = indexAt(it.x, size.width.toFloat(), plotLeft, endPad) }
                }
                .pointerInput(values) {
                    val plotLeft = yAxisWidth(measurer, axisMax).toFloat()
                    val endPad = 40.dp.toPx()
                    detectDragGestures { change, _ -> selected = indexAt(change.position.x, size.width.toFloat(), plotLeft, endPad) }
                },
        ) {
            if (values.isEmpty()) return@Canvas
            val labelBand = 18.dp.toPx()
            val plotLeft = yAxisWidth(measurer, axisMax).toFloat()
            val endPad = 40.dp.toPx()
            val plotBottom = size.height - labelBand
            val plotTop = 10.dp.toPx()
            val plotHeight = plotBottom - plotTop
            drawYGrid(measurer, viz, axisMax, step, plotLeft, plotTop, plotBottom, minValue)

            val plotWidth = size.width - plotLeft - endPad
            fun pt(i: Int) = Offset(plotLeft + plotWidth * frac(i), plotBottom - plotHeight * (values[i] - minValue) / (axisMax - minValue))

            val line = Path()
            values.indices.forEach { i ->
                val p = pt(i)
                if (i == 0) {
                    line.moveTo(p.x, p.y)
                } else {
                    // A stepped line holds the previous value until the next point, then rises.
                    if (stepped) line.lineTo(p.x, pt(i - 1).y)
                    line.lineTo(p.x, p.y)
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(pt(values.lastIndex).x, plotBottom)
                lineTo(pt(0).x, plotBottom)
                close()
            }
            if (zeroBased) drawPath(area, viz.seriesWash)
            drawPath(line, viz.series, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawLine(viz.baseline, Offset(plotLeft, plotBottom), Offset(size.width, plotBottom), strokeWidth = 1.dp.toPx())

            if (xs != null) {
                // Ticks at even steps of x, each with a short mark on the baseline; a label that would collide is skipped.
                var lastRight = Float.NEGATIVE_INFINITY
                xTicks.forEach { (x, label) ->
                    if (x < xMin || x > xMax) return@forEach
                    val tx = plotLeft + plotWidth * fracOf(x)
                    drawLine(viz.baseline, Offset(tx, plotBottom), Offset(tx, plotBottom + 3.dp.toPx()), strokeWidth = 1.dp.toPx())
                    val layout = measurer.measure(label, AxisStyle.copy(color = viz.textSecondary))
                    val left = (tx - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                    if (left < lastRight + 6.dp.toPx()) return@forEach
                    drawText(layout, topLeft = Offset(left, plotBottom + 4.dp.toPx()))
                    lastRight = left + layout.size.width
                }
            } else {
                xLabels.forEach { (i, label) ->
                    if (i !in values.indices) return@forEach
                    val layout = measurer.measure(label, AxisStyle.copy(color = viz.textSecondary))
                    val x = (pt(i).x - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                    drawText(layout, topLeft = Offset(x, plotBottom + 4.dp.toPx()))
                }
            }

            val end = pt(values.lastIndex)
            drawCircle(viz.surface, radius = 6.dp.toPx(), center = end)
            drawCircle(viz.series, radius = 4.dp.toPx(), center = end)
            val endLabel = measurer.measure(Format.compact(values.last().roundToInt()), AxisStyle.copy(color = viz.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 11.sp))
            drawText(endLabel, topLeft = Offset(end.x + 8.dp.toPx(), (end.y - endLabel.size.height / 2).coerceIn(0f, plotBottom - endLabel.size.height)))

            if (selected in values.indices) {
                val p = pt(selected)
                drawLine(viz.textSecondary, Offset(p.x, plotTop), Offset(p.x, plotBottom), strokeWidth = 1.dp.toPx())
                drawCircle(viz.surface, radius = 6.dp.toPx(), center = p)
                drawCircle(viz.series, radius = 4.dp.toPx(), center = p)
            }
        }
        Readout(readouts.getOrNull(selected), hint)
    }
}

data class HBar(
    val label: String,
    val value: Float,
    val valueLabel: String,
    val color: Color? = null,
    val leading: (@Composable () -> Unit)? = null,
    val onClick: (() -> Unit)? = null,
)

/** Ranked horizontal bars (or a meter list): name, bar from a shared baseline, one number at the end. */
@Composable
fun HBarList(items: List<HBar>, modifier: Modifier = Modifier, maxValue: Float? = null, barHeight: Dp = 10.dp) {
    val viz = LocalViz.current
    val max = maxValue ?: max(1f, items.maxOfOrNull { it.value } ?: 1f)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (item.onClick != null) Modifier.clickable(onClick = item.onClick) else Modifier)
                    .semantics { contentDescription = "${item.label}: ${item.valueLabel}" },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    item.leading?.let { it(); Spacer(Modifier.width(6.dp)) }
                    Text(item.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    Text(item.valueLabel, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                val fraction = (item.value / max).coerceIn(0f, 1f)
                Canvas(Modifier.fillMaxWidth().height(barHeight)) {
                    val w = size.width * fraction
                    if (w <= 0f) return@Canvas
                    val r = CornerRadius(min(4.dp.toPx(), w / 2))
                    val path = Path().apply {
                        addRoundRect(RoundRect(0f, 0f, w, size.height, topRightCornerRadius = r, bottomRightCornerRadius = r))
                    }
                    drawPath(path, item.color ?: viz.series)
                }
            }
        }
    }
}

data class Segment(val label: String, val value: Int, val color: Color)

/** One whole split into a few parts, each block labelled with its share where it fits, legend below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SegmentedBar(segments: List<Segment>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val total = segments.sumOf { it.value }.coerceAtLeast(1)
    Column(modifier) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .semantics {
                    contentDescription = segments.joinToString { "${it.label} ${it.value} (${it.value * 100 / total}%)" }
                },
        ) {
            val gap = 2.dp.toPx()
            val visible = segments.filter { it.value > 0 }
            val usable = size.width - gap * (visible.size - 1).coerceAtLeast(0)
            var x = 0f
            visible.forEach { seg ->
                val w = usable * seg.value / total
                drawRoundRect(seg.color, topLeft = Offset(x, 0f), size = Size(w, size.height), cornerRadius = CornerRadius(4.dp.toPx()))
                val pct = "${(seg.value * 100f / total).roundToInt()}%"
                val inkOnFill = if (seg.color.luminance() > 0.179f) Color(0xFF0B0B0B) else Color.White
                val layout = measurer.measure(pct, TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = inkOnFill))
                if (layout.size.width + 12.dp.toPx() < w) {
                    drawText(layout, topLeft = Offset(x + 6.dp.toPx(), (size.height - layout.size.height) / 2))
                }
                x += w + gap
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEach { LegendItem(it.color, "${it.label} ${Format.int(it.value)}") }
        }
    }
}

/** Sequential colour for a count, "nothing" first. */
fun heatColor(viz: VizColors, value: Int, max: Int): Color {
    if (value <= 0 || max <= 0) return viz.heat.first()
    val steps = viz.heat.size - 1
    val idx = ceil(value.toFloat() / max * steps).toInt().coerceIn(1, steps)
    return viz.heat[idx]
}

@Composable
fun HeatLegend(max: Int, modifier: Modifier = Modifier) {
    val viz = LocalViz.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(3.dp))
        viz.heat.forEach { Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(it)) }
        Spacer(Modifier.width(3.dp))
        Text("More (max ${Format.int(max)})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * A grid of cells coloured by count: used for the activity calendar (weeks x weekdays) and the
 * weekday x hour punch card. Tap a cell to read it.
 */
@Composable
fun HeatGrid(
    columns: Int,
    rows: Int,
    value: (col: Int, row: Int) -> Int?,
    readout: (col: Int, row: Int) -> String,
    modifier: Modifier = Modifier,
    rowLabels: List<String?> = emptyList(),
    columnLabels: Map<Int, String> = emptyMap(),
    hint: String = "Tap a square for details",
    maxCell: Dp = 16.dp,
) {
    val viz = LocalViz.current
    val measurer = rememberTextMeasurer()
    var selected by remember(columns, rows) { mutableStateOf<Pair<Int, Int>?>(null) }
    var max = 0
    for (c in 0 until columns) for (r in 0 until rows) max = max(max, value(c, r) ?: 0)

    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelWidth = if (rowLabels.isEmpty()) 0.dp else 28.dp
            val cell = min(maxCell.value, ((maxWidth - labelWidth).value) / columns).dp
            val topBand = if (columnLabels.isEmpty()) 0.dp else 14.dp
            Canvas(
                Modifier
                    .width(labelWidth + cell * columns)
                    .height(topBand + cell * rows)
                    .pointerInput(columns, rows) {
                        detectTapGestures { pos ->
                            val c = ((pos.x - labelWidth.toPx()) / cell.toPx()).toInt()
                            val r = ((pos.y - topBand.toPx()) / cell.toPx()).toInt()
                            selected = if (c in 0 until columns && r in 0 until rows && value(c, r) != null && selected != (c to r)) c to r else null
                        }
                    },
            ) {
                val cellPx = cell.toPx()
                val gap = (cellPx * 0.14f).coerceIn(1.dp.toPx(), 2.dp.toPx())
                val left = labelWidth.toPx()
                val top = topBand.toPx()
                rowLabels.forEachIndexed { r, label ->
                    if (label == null) return@forEachIndexed
                    val layout = measurer.measure(label, AxisStyle.copy(color = viz.textSecondary, fontSize = 9.sp))
                    drawText(layout, topLeft = Offset(0f, top + r * cellPx + (cellPx - layout.size.height) / 2))
                }
                var lastRight = Float.NEGATIVE_INFINITY
                columnLabels.toSortedMap().forEach { (c, label) ->
                    val layout = measurer.measure(label, AxisStyle.copy(color = viz.textSecondary, fontSize = 9.sp))
                    val x = (left + c * cellPx).coerceAtMost(size.width - layout.size.width)
                    if (x >= lastRight + 4.dp.toPx()) {
                        drawText(layout, topLeft = Offset(x, 0f))
                        lastRight = x + layout.size.width
                    }
                }
                for (c in 0 until columns) for (r in 0 until rows) {
                    val v = value(c, r) ?: continue
                    val isSel = selected == (c to r)
                    drawRoundRect(
                        color = heatColor(viz, v, max),
                        topLeft = Offset(left + c * cellPx + gap / 2, top + r * cellPx + gap / 2),
                        size = Size(cellPx - gap, cellPx - gap),
                        cornerRadius = CornerRadius(min(3.dp.toPx(), cellPx / 4)),
                    )
                    if (isSel) {
                        drawRoundRect(
                            color = viz.textPrimary,
                            topLeft = Offset(left + c * cellPx + gap / 2, top + r * cellPx + gap / 2),
                            size = Size(cellPx - gap, cellPx - gap),
                            cornerRadius = CornerRadius(min(3.dp.toPx(), cellPx / 4)),
                            style = Stroke(1.5.dp.toPx()),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        HeatLegend(max)
        Readout(selected?.let { (c, r) -> readout(c, r) }, hint)
    }
}
