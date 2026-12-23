package io.github.skeaner.flipclock.tv.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import io.github.skeaner.flipclock.tv.config.FlipClockConfig
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Direct Kotlin port of `srcs/card.c`:
 * Offscreen double-buffered rounded flip card with 300ms cosine folding animation.
 */
class FlipCardRenderer(private val typeface: Typeface) {
    companion object {
        const val MAX_PROGRESS_MS = 300L
        private const val HALF_PROGRESS_MS = MAX_PROGRESS_MS / 2L
        private const val PI = Math.PI
    }

    private var currentBitmap: Bitmap? = null
    private var previousBitmap: Bitmap? = null
    private var currentCanvas: Canvas? = null
    private var previousCanvas: Canvas? = null

    private var rect = IntRect(0, 0, 0, 0)
    private var text: String = ""
    private var subText: String? = null
    private var shouldRedraw = false
    private var hasRenderedOnce = false
    private var startTickMs = 0L

    private var textScale = 1.0f
    private var boxColor = 0xFF202020.toInt()
    private var textColor = 0xFFD0D0D0.toInt()
    private var backgroundColor = 0xFF000000.toInt()

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@FlipCardRenderer.typeface
        textAlign = Paint.Align.CENTER
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = this@FlipCardRenderer.typeface
        textAlign = Paint.Align.CENTER
    }
    private val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    private val boxRectF = RectF()
    private val refBounds = Rect()
    private val subRefBounds = Rect()
    private val srcRect = Rect()
    private val dstRect = Rect()

    private var mainBaselineOffset = 0f
    private var subBaselineOffset = 0f
    private var dividerHeight = 1
    private var cornerRadius = 0f
    private var subRectX = 0f
    private var subRectY = 0f
    private var subRectH = 0f

    fun applyStyle(config: FlipClockConfig) {
        val styleChanged = textScale != config.textScale ||
            boxColor != config.theme.boxColor ||
            textColor != config.theme.textColor ||
            backgroundColor != config.theme.backgroundColor

        textScale = config.textScale
        boxColor = config.theme.boxColor
        textColor = config.theme.textColor
        backgroundColor = config.theme.backgroundColor

        boxPaint.color = boxColor
        textPaint.color = textColor
        subTextPaint.color = textColor
        dividerPaint.color = backgroundColor

        if (styleChanged && rect.width > 0 && rect.height > 0) {
            updateFontMetrics()
            shouldRedraw = true
        }
    }

    fun setRect(newRect: IntRect) {
        val sizeChanged = rect.width != newRect.width || rect.height != newRect.height
        rect = newRect
        dividerHeight = max(1, rect.height / 100)
        cornerRadius = min(rect.height / 10f, min(rect.width, rect.height) / 2f)
        subRectH = rect.height / 10f
        subRectX = rect.height / 50f
        subRectY = rect.height - rect.height / 35f - subRectH

        if (sizeChanged && rect.width > 0 && rect.height > 0) {
            recreateBitmaps(rect.width, rect.height)
            updateFontMetrics()
            hasRenderedOnce = false
            shouldRedraw = true
        }
    }

    fun setText(newText: String) {
        if (text != newText) {
            text = newText
            shouldRedraw = true
        }
    }

    fun setSubText(newSubText: String?) {
        if (subText != newSubText) {
            subText = newSubText
            shouldRedraw = true
        }
    }

    fun startFlip(nowMs: Long) {
        startTickMs = nowMs
    }

    fun isAnimating(nowMs: Long): Boolean {
        if (startTickMs == 0L) return false
        return (nowMs - startTickMs) in 0 until MAX_PROGRESS_MS
    }

    fun draw(canvas: Canvas, nowMs: Long) {
        if (rect.width <= 0 || rect.height <= 0) return

        if (shouldRedraw) {
            redrawCard()
            shouldRedraw = false
        }

        val cur = currentBitmap ?: return
        val prev = previousBitmap ?: cur
        val progress = if (startTickMs == 0L) MAX_PROGRESS_MS else nowMs - startTickMs

        if (progress < 0L || progress >= MAX_PROGRESS_MS || startTickMs == 0L) {
            srcRect.set(0, 0, rect.width, rect.height)
            dstRect.set(rect.x, rect.y, rect.x + rect.width, rect.y + rect.height)
            canvas.drawBitmap(cur, srcRect, dstRect, bitmapPaint)
            return
        }

        val halfH = rect.height / 2

        // 1. Upper half of new (current) card
        srcRect.set(0, 0, rect.width, halfH)
        dstRect.set(rect.x, rect.y, rect.x + rect.width, rect.y + halfH)
        canvas.drawBitmap(cur, srcRect, dstRect, bitmapPaint)

        // 2. Lower half of old (previous) card
        srcRect.set(0, halfH, rect.width, rect.height)
        dstRect.set(rect.x, rect.y + halfH, rect.x + rect.width, rect.y + rect.height)
        canvas.drawBitmap(prev, srcRect, dstRect, bitmapPaint)

        // 3. Folding flap with cosine projection
        val upperHalf = progress <= HALF_PROGRESS_MS
        val angle = if (upperHalf) {
            PI * progress.toDouble() / MAX_PROGRESS_MS.toDouble()
        } else {
            PI * (1.0 - progress.toDouble() / MAX_PROGRESS_MS.toDouble())
        }
        val scale = cos(angle).coerceIn(0.0, 1.0)
        val flapH = (halfH * scale).roundToInt()
        if (flapH > 0) {
            if (upperHalf) {
                srcRect.set(0, 0, rect.width, halfH)
                val top = rect.y + (halfH * (1.0 - scale)).roundToInt()
                dstRect.set(rect.x, top, rect.x + rect.width, top + flapH)
                canvas.drawBitmap(prev, srcRect, dstRect, bitmapPaint)
            } else {
                srcRect.set(0, halfH, rect.width, rect.height)
                val top = rect.y + halfH
                dstRect.set(rect.x, top, rect.x + rect.width, top + flapH)
                canvas.drawBitmap(cur, srcRect, dstRect, bitmapPaint)
            }
        }
    }

    fun release() {
        currentBitmap?.recycle()
        previousBitmap?.recycle()
        currentBitmap = null
        previousBitmap = null
        currentCanvas = null
        previousCanvas = null
        hasRenderedOnce = false
    }

    private fun recreateBitmaps(w: Int, h: Int) {
        currentBitmap?.recycle()
        previousBitmap?.recycle()
        currentBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        previousBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        currentCanvas = Canvas(currentBitmap!!)
        previousCanvas = Canvas(previousBitmap!!)
    }

    private fun updateFontMetrics() {
        val h = rect.height.toFloat()
        val w = rect.width.toFloat()
        if (h <= 0f || w <= 0f) return

        // Match SDL_ttf em-size, with adaptive clamping so any TV system font fits cleanly inside the card
        var size = h * textScale
        textPaint.textSize = size
        textPaint.getTextBounds("0", 0, 1, refBounds)
        val digitW = refBounds.width().toFloat()
        val digitH = refBounds.height().toFloat()
        val maxDigitW = w * 0.42f * textScale
        val maxDigitH = h * 0.78f * textScale
        if (digitW > 0f && digitH > 0f) {
            val fitScale = min(
                if (digitW > maxDigitW) maxDigitW / digitW else 1f,
                if (digitH > maxDigitH) maxDigitH / digitH else 1f
            )
            if (fitScale < 1f) {
                size *= fitScale
                textPaint.textSize = size
                textPaint.getTextBounds("0", 0, 1, refBounds)
            }
        }
        mainBaselineOffset = -(refBounds.top + refBounds.bottom) / 2f

        val subSize = max(1f, subRectH * textScale)
        subTextPaint.textSize = subSize
        subTextPaint.getTextBounds("A", 0, 1, subRefBounds)
        subBaselineOffset = -(subRefBounds.top + subRefBounds.bottom) / 2f
    }

    private fun redrawCard() {
        val curBmp = currentBitmap ?: return
        val prevBmp = previousBitmap ?: return

        if (hasRenderedOnce) {
            // Swap buffers so previousBitmap holds the last settled frame
            currentBitmap = prevBmp
            previousBitmap = curBmp
            val tmpCanvas = currentCanvas
            currentCanvas = previousCanvas
            previousCanvas = tmpCanvas
        }

        val c = currentCanvas ?: return
        renderCardInto(c)

        if (!hasRenderedOnce) {
            previousCanvas?.let { renderCardInto(it) }
            hasRenderedOnce = true
        }
    }

    private fun renderCardInto(c: Canvas) {
        val w = rect.width.toFloat()
        val h = rect.height.toFloat()

        // Transparent clear so rounded corners blend cleanly over the background
        c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        // Rounded card box
        boxRectF.set(0f, 0f, w, h)
        if (cornerRadius <= 1f) {
            c.drawRect(boxRectF, boxPaint)
        } else {
            c.drawRoundRect(boxRectF, cornerRadius, cornerRadius, boxPaint)
        }

        // Monospace per-character digit rendering (matching `_draw_text` in srcs/card.c)
        if (text.isNotEmpty()) {
            val len = text.length
            val slotW = w / len.toFloat()
            val baselineY = h / 2f + mainBaselineOffset
            for (i in 0 until len) {
                val cx = slotW * i + slotW / 2f
                c.drawText(text, i, i + 1, cx, baselineY, textPaint)
            }
        }

        // Optional AM/PM indicator in bottom-left corner
        val sub = subText
        if (!sub.isNullOrEmpty()) {
            val len = sub.length
            val subW = subRectH * len
            val slotW = subW / len.toFloat()
            val baselineY = subRectY + subRectH / 2f + subBaselineOffset
            for (i in 0 until len) {
                val cx = subRectX + slotW * i + slotW / 2f
                c.drawText(sub, i, i + 1, cx, baselineY, subTextPaint)
            }
        }

        // Center horizontal split divider drawn in background color
        val divTop = (rect.height - dividerHeight) / 2f
        c.drawRect(0f, divTop, w, divTop + dividerHeight, dividerPaint)
    }
}
