package io.github.skeaner.flipclock.tv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlipClockLayoutTest {

    @Test
    fun computesLandscapeTwoCardLayoutFor1080pTv() {
        val layout = FlipClockLayout.compute(
            width = 1920,
            height = 1080,
            showSecond = false,
            showDate = true,
            cardScale = 1.0f,
            dateScale = 1.0f,
            measureDateHeight = { (it * 1.25f).toInt() }
        )

        assertNull(layout.secondRect)
        assertEquals(layout.hourRect.width, layout.hourRect.height)
        assertEquals(layout.hourRect.width, layout.minuteRect.width)
        assertEquals(layout.hourRect.y, layout.minuteRect.y)
        assertTrue(layout.minuteRect.x > layout.hourRect.x + layout.hourRect.width)
        assertTrue(layout.dateAreaY >= 0)
        assertTrue(layout.dateAreaY + layout.dateAreaHeight <= layout.hourRect.y)
        // Total height must stay inside screen bounds
        assertTrue(layout.hourRect.y + layout.hourRect.height <= 1080)
    }

    @Test
    fun computesLandscapeThreeCardLayoutFor4kTv() {
        val layout = FlipClockLayout.compute(
            width = 3840,
            height = 2160,
            showSecond = true,
            showDate = false,
            cardScale = 1.0f,
            dateScale = 1.0f,
            measureDateHeight = { 0 }
        )

        val sec = layout.secondRect
        assertNotNull(sec)
        assertEquals(layout.hourRect.width, layout.minuteRect.width)
        assertEquals(layout.minuteRect.width, sec!!.width)
        assertEquals(layout.hourRect.y, sec.y)
        // Cards centered horizontally
        val leftMargin = layout.hourRect.x
        val rightMargin = 3840 - (sec.x + sec.width)
        assertTrue(kotlin.math.abs(leftMargin - rightMargin) <= 2)
    }

    @Test
    fun shrinksProportionallyWhenDateScaleIsLarge() {
        val normal = FlipClockLayout.compute(
            width = 1920,
            height = 1080,
            showSecond = false,
            showDate = true,
            cardScale = 1.1f,
            dateScale = 1.0f,
            measureDateHeight = { (it * 1.3f).toInt() }
        )
        val hugeDate = FlipClockLayout.compute(
            width = 1920,
            height = 1080,
            showSecond = false,
            showDate = true,
            cardScale = 1.1f,
            dateScale = 2.0f,
            measureDateHeight = { (it * 1.3f).toInt() }
        )

        assertTrue(hugeDate.hourRect.height <= normal.hourRect.height)
        assertTrue(hugeDate.hourRect.y + hugeDate.hourRect.height <= 1080)
    }
}
