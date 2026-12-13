package com.trophytracker.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DateTicksTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun ticks(from: String, to: String) = dateTicks(d(from), d(to)).map { it.first }

    @Test fun shortSpan_usesWeeklyStepsFromTheStart() {
        assertEquals(listOf(d("2026-11-20"), d("2026-11-27"), d("2026-12-04")), ticks("2026-11-20", "2026-12-06"))
    }

    @Test fun fewDays_usesDailySteps() {
        assertEquals(listOf(d("2026-12-01"), d("2026-12-02"), d("2026-12-03")), ticks("2026-12-01", "2026-12-03"))
    }

    @Test fun months_sitOnTheFirst() {
        assertEquals(
            listOf(d("2026-08-01"), d("2026-09-01"), d("2026-10-01"), d("2026-11-01"), d("2026-12-01")),
            ticks("2026-07-14", "2026-12-06"),
        )
    }

    @Test fun longSpan_usesQuarterOrYearSteps() {
        assertEquals(listOf(d("2025-01-01"), d("2025-07-01"), d("2026-01-01"), d("2026-07-01")), ticks("2024-11-02", "2026-12-06"))
        assertEquals(listOf(d("2020-01-01"), d("2022-01-01"), d("2024-01-01"), d("2026-01-01")), ticks("2019-05-02", "2026-12-06"))
    }

    @Test fun evenSpacing_andNeverMoreThanFive() {
        listOf("2026-12-05", "2026-11-01", "2026-03-15", "2023-06-01", "2009-01-01").forEach { from ->
            val t = ticks(from, "2026-12-06")
            assert(t.size in 1..5) { "$from: $t" }
        }
    }

    @Test fun sameDay_singleTick() {
        assertEquals(listOf(d("2026-12-06")), ticks("2026-12-06", "2026-12-06"))
    }
}
