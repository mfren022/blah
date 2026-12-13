package com.trophytracker.app.ui.components

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

object Format {
    private val integer get() = NumberFormat.getIntegerInstance()

    fun int(n: Int): String = integer.format(n)
    fun int(n: Long): String = integer.format(n)

    /** 1,284 / 12.9K / 4.2M. */
    fun compact(n: Int): String = when {
        abs(n) < 10_000 -> int(n)
        abs(n) < 1_000_000 -> String.format(Locale.getDefault(), "%.1fK", n / 1000.0).replace(".0K", "K")
        else -> String.format(Locale.getDefault(), "%.1fM", n / 1_000_000.0).replace(".0M", "M")
    }

    fun percent(value: Double, decimals: Int = 0): String =
        String.format(Locale.getDefault(), "%.${decimals}f%%", value)

    fun rate(rate: Float?): String = when {
        rate == null -> "–"
        rate < 1f -> String.format(Locale.getDefault(), "%.1f%%", rate)
        else -> String.format(Locale.getDefault(), "%.1f%%", rate).replace(".0%", "%")
    }

    fun hours(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h >= 100 -> "${int(h)} h"
            h > 0 -> "$h h ${m} m"
            else -> "$m m"
        }
    }

    fun relative(epochMillis: Long?, now: Long = System.currentTimeMillis()): String {
        if (epochMillis == null || epochMillis <= 0) return "never"
        val diff = (now - epochMillis).coerceAtLeast(0)
        val minutes = diff / 60_000
        return when {
            minutes < 1 -> "just now"
            minutes < 60 -> "$minutes min ago"
            minutes < 24 * 60 -> "${minutes / 60} h ago"
            minutes < 2 * 24 * 60 -> "yesterday"
            minutes < 30L * 24 * 60 -> "${minutes / (24 * 60)} days ago"
            else -> date(epochMillis)
        }
    }

    fun date(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    fun date(day: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(day)

    fun dateTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .format(Instant.ofEpochMilli(epochMillis).atZone(zone))

    fun monthShort(day: LocalDate): String = DateTimeFormatter.ofPattern("MMM", Locale.getDefault()).format(day)
    fun monthYear(day: LocalDate): String = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()).format(day)
    fun monthShortYear(day: LocalDate): String = DateTimeFormatter.ofPattern("MMM ''yy", Locale.getDefault()).format(day)
    fun dayMonth(day: LocalDate): String = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(day)

    fun trophies(n: Int): String = if (n == 1) "1 trophy" else "${int(n)} trophies"

    fun days(n: Int): String = if (n == 1) "1 day" else "${int(n)} days"

    /** Round tick step for an axis reaching [max]. */
    fun niceStep(max: Float, targetTicks: Int = 4): Float {
        if (max <= 0f) return 1f
        val raw = max / targetTicks
        val magnitude = Math.pow(10.0, Math.floor(Math.log10(raw.toDouble()))).toFloat()
        val residual = raw / magnitude
        val nice = when {
            residual <= 1f -> 1f
            residual <= 2f -> 2f
            residual <= 2.5f -> 2.5f
            residual <= 5f -> 5f
            else -> 10f
        }
        return (nice * magnitude).coerceAtLeast(1f)
    }
}
