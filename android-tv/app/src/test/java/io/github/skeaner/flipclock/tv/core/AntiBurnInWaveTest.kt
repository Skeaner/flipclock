package io.github.skeaner.flipclock.tv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiBurnInWaveTest {

    @Test
    fun rendersValidMonochromeAdditivePixelsMidSweep() {
        val generator = WaveFieldGenerator()
        val pixels = IntArray(WaveFieldGenerator.TEX_W * WaveFieldGenerator.TEX_H)

        val rendered = generator.renderFrame(elapsedMs = 4000L, durationSec = 8, outPixels = pixels)
        assertTrue(rendered)

        var maxBrightness = 0
        for (px in pixels) {
            val a = (px ushr 24) and 0xFF
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            assertEquals(0xFF, a)
            assertEquals(r, g)
            assertEquals(g, b)
            if (r > maxBrightness) maxBrightness = r
        }
        assertTrue("Expected visible wave highlight at mid-sweep", maxBrightness > 20)
    }

    @Test
    fun stopsRenderingAfterDurationEnds() {
        val generator = WaveFieldGenerator()
        val pixels = IntArray(WaveFieldGenerator.TEX_W * WaveFieldGenerator.TEX_H)

        assertFalse(generator.renderFrame(elapsedMs = 8000L, durationSec = 8, outPixels = pixels))
        assertFalse(generator.renderFrame(elapsedMs = 1000L, durationSec = 0, outPixels = pixels))
    }
}
