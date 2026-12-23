package io.github.skeaner.flipclock.tv.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DateFormatterTest {

    @Test
    fun formatsEnglishDefaultAndFullPatterns() {
        // 2026-12-22 Tuesday (monthZeroBased=11, dayOfWeekZeroSunday=2)
        assertEquals(
            "2026-12-22 Tue",
            DateFormatter.format("yyyy-MM-dd EE", "en", 2026, 11, 22, 2)
        )
        assertEquals(
            "Tuesday, December 22, 2026",
            DateFormatter.format("EEEE, MMMM d, yyyy", "en", 2026, 11, 22, 2)
        )
        assertEquals(
            "26/5/3 Sun",
            DateFormatter.format("yy/M/d E", "en", 2026, 4, 3, 0)
        )
        assertEquals(
            "May 03",
            DateFormatter.format("MMM dd", "en", 2026, 4, 3, 0)
        )
    }

    @Test
    fun formatsChinesePatterns() {
        assertEquals(
            "2026年12月22日 星期二",
            DateFormatter.format("yyyy年MM月dd日 EEEE", "zh", 2026, 11, 22, 2)
        )
        assertEquals(
            "2026-12-22 周二",
            DateFormatter.format("yyyy-MM-dd EE", "zh", 2026, 11, 22, 2)
        )
        assertEquals(
            "十二月 12月 星期日",
            DateFormatter.format("MMMM MMM EEEE", "zh", 2026, 11, 20, 0)
        )
    }

    @Test
    fun handlesEscapedLiteralsAndDoubleApostrophes() {
        assertEquals(
            "Week 2026 '12'",
            DateFormatter.format("'Week' yyyy ''MM''", "en", 2026, 11, 22, 2)
        )
        assertEquals(
            "Week 2026 'MM'",
            DateFormatter.format("'Week' yyyy '''MM'''", "en", 2026, 11, 22, 2)
        )
        assertEquals(
            "It's Tue",
            DateFormatter.format("'It''s' EE", "en", 2026, 11, 22, 2)
        )
    }
}
