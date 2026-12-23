package io.github.skeaner.flipclock.tv.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure Kotlin pixel generator ported from `_flipclock_clock_draw_wave` in `srcs/clock.c`.
 * Kept Android-free so it can be unit-tested on the JVM.
 */
class WaveFieldGenerator {
    companion object {
        const val TEX_W = 320
        const val TEX_H = 180
        private const val PI = Math.PI

        private val GAUSS_LUT = DoubleArray(256) { i ->
            val z = (i.toDouble() / 255.0) * 4.0
            exp(-0.5 * z * z)
        }

        internal fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
            return t * t * (3.0 - 2.0 * t)
        }

        internal fun gauss(dist: Double, sigma: Double): Double {
            val z = dist / sigma
            if (z >= 4.0) return 0.0
            val idx = (z * (255.0 / 4.0)).toInt().coerceIn(0, 255)
            return GAUSS_LUT[idx]
        }
    }

    /**
     * Renders one frame of the monochrome twisted silk light ribbon into [outPixels] (length >= TEX_W * TEX_H).
     * Returns false when the sweep has completed (progress >= 1.0) or duration is invalid.
     */
    fun renderFrame(elapsedMs: Long, durationSec: Int, outPixels: IntArray): Boolean {
        if (durationSec <= 0 || outPixels.size < TEX_W * TEX_H) return false
        val durationMs = durationSec * 1000.0
        val p = (elapsedMs.toDouble() / durationMs).coerceAtLeast(0.0)
        if (p >= 1.0) return false

        val timeSec = elapsedMs.toDouble() / 1000.0
        val fade = smoothstep(0.0, 0.14, p) * smoothstep(1.0, 0.86, p)
        val pGlide = 0.35 * p + 0.65 * smoothstep(0.0, 1.0, p)
        val cxNorm = -0.22 + 1.44 * pGlide
        val breath = 1.0 + 0.22 * sin(timeSec * 1.35)

        val invH = 1.0 / (TEX_H - 1.0)
        val invW = 1.0 / (TEX_W - 1.0)

        for (yi in 0 until TEX_H) {
            val yn = yi * invH
            val e1 = cxNorm +
                (0.095 * breath) * sin(PI * yn * 1.35 - timeSec * 1.55 + 0.8) +
                0.028 * sin(2.0 * PI * yn * 1.25 + timeSec * 2.15)
            val e2 = cxNorm -
                0.075 * sin(PI * yn * 1.15 + timeSec * 1.15 + 0.3) +
                0.026 * cos(PI * yn * 1.9 - timeSec * 1.85)
            val e3 = cxNorm - 0.045 +
                0.068 * sin(PI * yn * 1.65 - timeSec * 2.05 + 2.1) +
                0.018 * sin(3.0 * PI * yn + timeSec * 2.5)

            val left = if (e1 < e2) e1 else e2
            val right = if (e1 > e2) e1 else e2
            val span = (right - left).coerceAtLeast(0.012)
            val pinch = min(1.65, 0.090 / (span + 0.042))
            val shimmer = 0.68 + 0.32 * sin(PI * yn * 1.7 - timeSec * 2.3)
            val vMod = (0.68 + 0.32 * sin(PI * (0.10 + 0.80 * yn))) * shimmer
            val mid = 0.5 * (e1 + e2)
            val rowScale = vMod * fade
            val rowOffset = yi * TEX_W
            val e1GeE2 = e1 >= e2
            val invSpan = 1.0 / span

            for (xi in 0 until TEX_W) {
                val xn = xi * invW
                var value = 0.0

                if (xn > left - 0.018 && xn < right + 0.018) {
                    val inMask = smoothstep(left - 0.018, left + 0.010, xn) *
                        smoothstep(right + 0.018, right - 0.010, xn)
                    if (inMask > 0.001) {
                        val u = (if (e1GeE2) (xn - left) * invSpan else (right - xn) * invSpan)
                            .coerceIn(0.0, 1.0)
                        value += inMask * (0.18 + 0.82 * u * u) * 0.115 * pinch
                    }
                }

                val d1 = abs(xn - e1)
                if (d1 < 0.09) value += gauss(d1, 0.015) * 0.115

                val d2 = abs(xn - e2)
                if (d2 < 0.10) value += gauss(d2, 0.020) * 0.068

                val d3 = abs(xn - e3)
                if (d3 < 0.08) value += gauss(d3, 0.017) * 0.052

                val dm = abs(xn - mid)
                if (dm < 0.24) value += gauss(dm, 0.068) * 0.036

                value *= rowScale
                if (value > 1.0) value = 1.0
                val v = (value * 255.0).toInt().coerceIn(0, 255)
                outPixels[rowOffset + xi] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
            }
        }
        return true
    }
}

/**
 * Android Canvas renderer for [WaveFieldGenerator], reusing its Bitmap and pixel array with zero per-frame allocations.
 */
class AntiBurnInWaveRenderer {
    private val generator = WaveFieldGenerator()
    private val pixels = IntArray(WaveFieldGenerator.TEX_W * WaveFieldGenerator.TEX_H)
    private var bitmap: Bitmap? = null
    private val srcRect = Rect(0, 0, WaveFieldGenerator.TEX_W, WaveFieldGenerator.TEX_H)
    private val dstRect = Rect()
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }

    fun draw(canvas: Canvas, width: Int, height: Int, elapsedMs: Long, durationSec: Int) {
        if (width <= 0 || height <= 0) return
        if (!generator.renderFrame(elapsedMs, durationSec, pixels)) return

        val bmp = bitmap ?: Bitmap.createBitmap(
            WaveFieldGenerator.TEX_W,
            WaveFieldGenerator.TEX_H,
            Bitmap.Config.ARGB_8888
        ).also { bitmap = it }

        bmp.setPixels(
            pixels,
            0,
            WaveFieldGenerator.TEX_W,
            0,
            0,
            WaveFieldGenerator.TEX_W,
            WaveFieldGenerator.TEX_H
        )
        dstRect.set(0, 0, width, height)
        canvas.drawBitmap(bmp, srcRect, dstRect, paint)
    }

    fun release() {
        bitmap?.recycle()
        bitmap = null
    }
}
