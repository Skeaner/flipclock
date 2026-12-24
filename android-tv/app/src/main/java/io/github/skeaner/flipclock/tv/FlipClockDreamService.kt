package io.github.skeaner.flipclock.tv

import android.content.pm.ActivityInfo
import android.service.dreams.DreamService
import android.view.View
import android.view.ViewGroup
import io.github.skeaner.flipclock.tv.config.ConfigStore
import io.github.skeaner.flipclock.tv.core.FlipClockView

/**
 * Standard Android TV / Xiaomi TV DreamService screensaver.
 * Non-interactive so pressing any TV remote key cleanly dismisses the screensaver.
 */
class FlipClockDreamService : DreamService() {
    private var clockView: FlipClockView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true
        window?.let { w ->
            w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            runCatching {
                w.attributes = w.attributes.apply {
                    screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }
        }

        val view = FlipClockView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            updateConfig(ConfigStore.load(this@FlipClockDreamService))
        }
        clockView = view
        setContentView(view)
        hideSystemUi()
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        hideSystemUi()
        clockView?.start(triggerWaveImmediately = false)
    }

    override fun onDreamingStopped() {
        clockView?.stop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        clockView?.release()
        clockView = null
        super.onDetachedFromWindow()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window?.decorView?.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
    }
}
