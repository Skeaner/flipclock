package io.github.skeaner.flipclock.tv

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import io.github.skeaner.flipclock.tv.config.ConfigStore
import io.github.skeaner.flipclock.tv.core.FlipClockView

/**
 * Fullscreen live preview launched from MainSettingsActivity.
 * Remote shortcuts:
 * - OK / DPAD_CENTER / ENTER: preview or stop the anti-burn-in light wave
 * - DPAD_LEFT / DPAD_RIGHT: toggle seconds card temporarily
 * - DPAD_UP / DPAD_DOWN: toggle 12h / 24h format temporarily
 * - BACK: exit preview
 */
class PreviewActivity : Activity() {
    companion object {
        const val EXTRA_TRIGGER_WAVE = "trigger_wave"
        const val EXTRA_SCREENSAVER_MODE = "screensaver_mode"
    }

    private lateinit var clockView: FlipClockView
    private lateinit var hintBanner: TextView
    private var screensaverMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_preview)

        clockView = findViewById(R.id.clock_view)
        clockView.updateConfig(ConfigStore.load(this))

        hintBanner = findViewById(R.id.hint_banner)
        screensaverMode = intent.getBooleanExtra(EXTRA_SCREENSAVER_MODE, false)

        if (screensaverMode) {
            hintBanner.visibility = View.GONE
        } else {
            // Auto-fade hint after 4 seconds so the preview stays clean
            hintBanner.postDelayed({
                hintBanner.animate().alpha(0f).setDuration(600L).start()
            }, 4000L)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUi()
        val triggerWave = intent.getBooleanExtra(EXTRA_TRIGGER_WAVE, false)
        intent.removeExtra(EXTRA_TRIGGER_WAVE)
        clockView.start(triggerWaveImmediately = triggerWave)
    }

    override fun onPause() {
        clockView.stop()
        super.onPause()
    }

    override fun onDestroy() {
        clockView.release()
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (screensaverMode) {
            if (keyCode == KeyEvent.KEYCODE_POWER) {
                finish()
                return false
            }
            finish()
            return true
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_SPACE -> {
                clockView.triggerWavePreview()
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val cfg = clockView.getConfig()
                clockView.updateConfig(cfg.copy(showSecond = !cfg.showSecond))
                true
            }
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                val cfg = clockView.getConfig()
                clockView.updateConfig(cfg.copy(ampm = !cfg.ampm))
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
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
