package io.github.skeaner.flipclock.tv.core

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import io.github.skeaner.flipclock.tv.config.FlipClockConfig
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

/**
 * Fullscreen flip clock view with:
 * - Low-CPU idle mode (polls every 100ms, only invalidates on time/wave changes)
 * - 60 FPS smooth flip & anti-burn-in light wave animation via postOnAnimation
 * - System bold sans-serif typeface (zero bundled font overhead)
 */
class FlipClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object {
        private const val IDLE_CHECK_INTERVAL_MS = 100L
    }

    private val clockTypeface: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val hourCard = FlipCardRenderer(clockTypeface)
    private val minuteCard = FlipCardRenderer(clockTypeface)
    private val secondCard = FlipCardRenderer(clockTypeface)
    private val waveRenderer = AntiBurnInWaveRenderer()

    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = clockTypeface
        textAlign = Paint.Align.CENTER
    }
    private val dateBounds = Rect()

    private var config = FlipClockConfig()
    private var layoutResult: ClockLayoutResult? = null
    private var dateText = ""
    private var dateBaselineY = 0f

    private var lastYear = -1
    private var lastMonth = -1
    private var lastDay = -1
    private var lastDayOfWeek = -1
    private var lastHour24 = -1
    private var lastMinute = -1
    private var lastSecond = -1

    private var waveActive = false
    private var waveStartTickMs = 0L
    private var waveLastTickMs = 0L

    private var running = false
    private var wasAnimating = false
    private var animationFrameScheduled = false

    private val mainHandler = Handler(Looper.getMainLooper())

    private val animationFrameRunnable = Runnable {
        animationFrameScheduled = false
        if (running) {
            invalidate()
        }
    }

    private val idleTickRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val nowMs = SystemClock.uptimeMillis()
            val dirty = updateClockAndWaveState(nowMs, allowFlip = true)
            val animating = isAnimating(nowMs)
            if (dirty || animating || wasAnimating) {
                invalidate()
            }
            mainHandler.postDelayed(this, IDLE_CHECK_INTERVAL_MS)
        }
    }

    init {
        applyConfigInternal(config)
    }

    fun updateConfig(newConfig: FlipClockConfig) {
        config = newConfig
        applyConfigInternal(config)
        if (width > 0 && height > 0) {
            recomputeLayout(width, height)
        }
        syncClockImmediate(SystemClock.uptimeMillis())
        invalidate()
    }

    fun getConfig(): FlipClockConfig = config

    fun start(triggerWaveImmediately: Boolean = false) {
        if (running) {
            if (triggerWaveImmediately) triggerWavePreview()
            return
        }
        running = true
        val nowMs = SystemClock.uptimeMillis()
        waveLastTickMs = nowMs
        if (triggerWaveImmediately) {
            waveActive = true
            waveStartTickMs = nowMs
        } else {
            waveActive = false
        }
        syncClockImmediate(nowMs)
        invalidate()
        mainHandler.removeCallbacks(idleTickRunnable)
        mainHandler.postDelayed(idleTickRunnable, IDLE_CHECK_INTERVAL_MS)
    }

    fun stop() {
        running = false
        mainHandler.removeCallbacks(idleTickRunnable)
        removeCallbacks(animationFrameRunnable)
        animationFrameScheduled = false
        wasAnimating = false
        waveActive = false
    }

    fun release() {
        stop()
        hourCard.release()
        minuteCard.release()
        secondCard.release()
        waveRenderer.release()
    }

    fun triggerWavePreview() {
        val nowMs = SystemClock.uptimeMillis()
        if (waveActive) {
            waveActive = false
            waveLastTickMs = nowMs
        } else {
            waveActive = true
            waveStartTickMs = nowMs
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            recomputeLayout(w, h)
            syncClockImmediate(SystemClock.uptimeMillis())
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        release()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val nowMs = SystemClock.uptimeMillis()

        // Keep wave termination accurate during 60fps animation frames
        if (waveActive && nowMs - waveStartTickMs >= config.waveDurationSec * 1000L) {
            waveActive = false
            waveLastTickMs = nowMs
        }

        // 1. Background
        canvas.drawColor(config.theme.backgroundColor)

        // 2. Top date & weekday display (no background)
        if (config.showDate && dateText.isNotEmpty() && layoutResult != null) {
            canvas.drawText(dateText, width / 2f, dateBaselineY, datePaint)
        }

        // 3. Flip cards
        hourCard.draw(canvas, nowMs)
        minuteCard.draw(canvas, nowMs)
        if (config.showSecond) {
            secondCard.draw(canvas, nowMs)
        }

        // 4. Anti-burn-in light wave overlay (ADD blend over cards)
        if (waveActive) {
            waveRenderer.draw(canvas, width, height, nowMs - waveStartTickMs, config.waveDurationSec)
        }

        // 5. Schedule next frame ONLY while animating (or one final settle frame)
        val animating = isAnimating(nowMs)
        if (running && (animating || wasAnimating)) {
            scheduleNextAnimationFrame()
        }
        wasAnimating = animating
    }

    private fun scheduleNextAnimationFrame() {
        if (!animationFrameScheduled) {
            animationFrameScheduled = true
            postOnAnimation(animationFrameRunnable)
        }
    }

    private fun isAnimating(nowMs: Long): Boolean {
        return waveActive ||
            hourCard.isAnimating(nowMs) ||
            minuteCard.isAnimating(nowMs) ||
            (config.showSecond && secondCard.isAnimating(nowMs))
    }

    private fun applyConfigInternal(cfg: FlipClockConfig) {
        hourCard.applyStyle(cfg)
        minuteCard.applyStyle(cfg)
        secondCard.applyStyle(cfg)
        datePaint.color = cfg.theme.dateColor
    }

    private fun recomputeLayout(w: Int, h: Int) {
        val result = FlipClockLayout.compute(
            width = w,
            height = h,
            showSecond = config.showSecond,
            showDate = config.showDate,
            cardScale = config.cardScale,
            dateScale = config.dateScale,
            measureDateHeight = { fontSizePx ->
                datePaint.textSize = fontSizePx
                val fm = datePaint.fontMetrics
                max(1, ceil((fm.descent - fm.ascent).toDouble()).toInt())
            }
        )
        layoutResult = result
        hourCard.setRect(result.hourRect)
        minuteCard.setRect(result.minuteRect)
        result.secondRect?.let { secondCard.setRect(it) }
        updateDateTextMetrics()
    }

    private fun updateDateTextMetrics() {
        val layout = layoutResult ?: return
        if (!config.showDate || dateText.isEmpty() || width <= 0) return

        var fontSize = max(1f, layout.dateFontSizePx)
        datePaint.textSize = fontSize
        val measuredW = datePaint.measureText(dateText)
        val maxW = width * 0.9f
        if (maxW > 0f && measuredW > maxW) {
            fontSize = max(1f, fontSize * (maxW / measuredW))
            datePaint.textSize = fontSize
        }
        datePaint.getTextBounds(dateText, 0, dateText.length, dateBounds)
        val inkCenterOffset = -(dateBounds.top + dateBounds.bottom) / 2f
        val centerY = layout.dateAreaY + layout.dateAreaHeight / 2f
        val minBaseline = -dateBounds.top.toFloat()
        dateBaselineY = max(minBaseline, centerY + inkCenterOffset)
    }

    private fun syncClockImmediate(nowMs: Long) {
        lastYear = -1
        lastMonth = -1
        lastDay = -1
        lastDayOfWeek = -1
        lastHour24 = -1
        lastMinute = -1
        lastSecond = -1
        updateClockAndWaveState(nowMs, allowFlip = false)
    }

    private fun updateClockAndWaveState(nowMs: Long, allowFlip: Boolean): Boolean {
        var dirty = false
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val second = cal.get(Calendar.SECOND)

        if (hour24 != lastHour24) {
            lastHour24 = hour24
            if (config.ampm) {
                val h12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
                val ampmText = if (hour24 >= 12) "PM" else "AM"
                hourCard.setSubText(ampmText)
                hourCard.setText(h12.toString())
            } else {
                hourCard.setSubText(null)
                hourCard.setText(String.format(Locale.US, "%02d", hour24))
            }
            if (allowFlip) hourCard.startFlip(nowMs)
            dirty = true
        }

        if (minute != lastMinute) {
            lastMinute = minute
            minuteCard.setText(String.format(Locale.US, "%02d", minute))
            if (allowFlip) minuteCard.startFlip(nowMs)
            dirty = true
        }

        if (config.showSecond && second != lastSecond) {
            lastSecond = second
            secondCard.setText(String.format(Locale.US, "%02d", second))
            if (allowFlip) secondCard.startFlip(nowMs)
            dirty = true
        } else {
            lastSecond = second
        }

        if (config.showDate &&
            (year != lastYear || month != lastMonth || day != lastDay || dow != lastDayOfWeek)
        ) {
            lastYear = year
            lastMonth = month
            lastDay = day
            lastDayOfWeek = dow
            dateText = DateFormatter.format(config.dateFormat, config.dateLang, cal)
            updateDateTextMetrics()
            dirty = true
        }

        if (waveActive) {
            if (nowMs - waveStartTickMs >= config.waveDurationSec * 1000L) {
                waveActive = false
                waveLastTickMs = nowMs
                dirty = true
            }
        } else if (config.waveIntervalSec > 0 && allowFlip) {
            if (nowMs - waveLastTickMs >= config.waveIntervalSec * 1000L) {
                waveActive = true
                waveStartTickMs = nowMs
                dirty = true
            }
        }

        return dirty
    }
}
