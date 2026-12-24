package io.github.skeaner.flipclock.tv

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import io.github.skeaner.flipclock.tv.config.ClockTheme
import io.github.skeaner.flipclock.tv.config.ConfigStore
import io.github.skeaner.flipclock.tv.config.FlipClockConfig
import io.github.skeaner.flipclock.tv.core.AccessibilityGuardHelper
import io.github.skeaner.flipclock.tv.core.AdbKeepAliveHelper
import io.github.skeaner.flipclock.tv.core.DateFormatter
import io.github.skeaner.flipclock.tv.core.FlipClockView
import java.util.Calendar
import java.util.Locale

/**
 * TV remote (D-Pad) friendly settings & launcher screen.
 * Left pane: focusable settings list (Up/Down to navigate, OK / Left / Right to change).
 * Right pane: live mini FlipClock preview + scrollable Xiaomi TV ADB activation commands.
 */
class MainSettingsActivity : Activity() {

    private lateinit var config: FlipClockConfig
    private lateinit var previewClock: FlipClockView
    private val valueViews = mutableMapOf<String, TextView>()
    private var lastFocusedLeftRow: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ConfigStore.load(this)
        setContentView(R.layout.activity_main_settings)

        previewClock = findViewById(R.id.preview_clock)
        previewClock.updateConfig(config)

        val accessibilityComponent = "${BuildConfig.APPLICATION_ID}/.FlipClockAccessibilityService"
        val revivalComponent = "${BuildConfig.APPLICATION_ID}/.FlipClockRevivalListener"
        val dreamComponent = "${BuildConfig.APPLICATION_ID}/.FlipClockDreamService"
        findViewById<TextView>(R.id.tv_adb_guide_body).text =
            getString(
                R.string.adb_guide_body,
                accessibilityComponent,
                BuildConfig.APPLICATION_ID,
                revivalComponent,
                dreamComponent
            )

        RevivalSync.ensure(this)
        bindSettingRows()
        bindAdbGuidePanel()
        refreshAllValues()
        findViewById<View>(R.id.row_preview_fullscreen).requestFocus()
    }

    override fun onResume() {
        super.onResume()
        config = ConfigStore.load(this)
        RevivalSync.ensure(this)
        AccessibilityGuardHelper.restoreAllIfConfigured(this)
        previewClock.updateConfig(config)
        previewClock.start(triggerWaveImmediately = false)
        refreshAllValues()
    }

    override fun onPause() {
        previewClock.stop()
        super.onPause()
    }

    override fun onDestroy() {
        previewClock.release()
        super.onDestroy()
    }

    private fun bindAdbGuidePanel() {
        val adbGuidePanel = findViewById<View>(R.id.adb_guide_panel)
        val adbGuideScroll = findViewById<ScrollView>(R.id.adb_guide_scroll)
        val scrollStepPx = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            48f,
            resources.displayMetrics
        ).toInt().coerceAtLeast(1)

        adbGuideScroll.setOnFocusChangeListener { _, hasFocus ->
            adbGuidePanel.isSelected = hasFocus
        }

        adbGuideScroll.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        adbGuideScroll.smoothScrollBy(0, -scrollStepPx)
                        return@setOnKeyListener true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        adbGuideScroll.smoothScrollBy(0, scrollStepPx)
                        return@setOnKeyListener true
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        (lastFocusedLeftRow ?: findViewById(R.id.row_preview_fullscreen)).requestFocus()
                        return@setOnKeyListener true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        return@setOnKeyListener true
                    }
                }
            }
            false
        }
    }

    private fun bindSettingRows() {
        bindActionRow(R.id.row_preview_fullscreen) {
            openPreview(triggerWave = false)
        }

        bindActionRow(R.id.row_preview_wave) {
            previewClock.triggerWavePreview()
        }

        valueViews["xiaomi_status"] = findViewById(R.id.val_xiaomi_status)
        bindActionRow(R.id.row_xiaomi_status) {
            if (FlipClockAccessibilityService.showOverlayForTest()) {
                return@bindActionRow
            }
            val opened = runCatching {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                true
            }.getOrDefault(false)
            if (!opened) {
                Toast.makeText(this, R.string.toast_enable_accessibility_via_adb, Toast.LENGTH_LONG).show()
            }
        }

        bindOptionRow(
            rowId = R.id.row_xiaomi_takeover,
            valueViewId = R.id.val_xiaomi_takeover,
            key = "xiaomi_takeover",
            onStep = { _ ->
                updateConfig(config.copy(xiaomiTakeoverEnabled = !config.xiaomiTakeoverEnabled))
            }
        )

        bindOptionRow(
            rowId = R.id.row_idle_timeout,
            valueViewId = R.id.val_idle_timeout,
            key = "idle_timeout",
            onStep = { dir ->
                val list = FlipClockConfig.IDLE_TIMEOUT_MIN_PRESETS
                val idx = list.indexOf(config.idleTimeoutMin).let { if (it < 0) 0 else it }
                val next = list[(idx + dir + list.size) % list.size]
                updateConfig(config.copy(idleTimeoutMin = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_keep_adb,
            valueViewId = R.id.val_keep_adb,
            key = "keep_adb",
            onStep = { _ ->
                val next = !config.keepAdbEnabled
                updateConfig(config.copy(keepAdbEnabled = next))
                if (next) {
                    if (AdbKeepAliveHelper.hasWriteSecureSettingsPermission(this)) {
                        AdbKeepAliveHelper.ensureAdbEnabled(this)
                    } else {
                        Toast.makeText(
                            this,
                            R.string.toast_grant_write_secure_settings,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )

        bindOptionRow(
            rowId = R.id.row_ampm,
            valueViewId = R.id.val_ampm,
            key = "ampm",
            onStep = { _ -> updateConfig(config.copy(ampm = !config.ampm)) }
        )

        bindOptionRow(
            rowId = R.id.row_show_second,
            valueViewId = R.id.val_show_second,
            key = "show_second",
            onStep = { _ -> updateConfig(config.copy(showSecond = !config.showSecond)) }
        )

        bindOptionRow(
            rowId = R.id.row_show_date,
            valueViewId = R.id.val_show_date,
            key = "show_date",
            onStep = { _ -> updateConfig(config.copy(showDate = !config.showDate)) }
        )

        bindOptionRow(
            rowId = R.id.row_date_lang,
            valueViewId = R.id.val_date_lang,
            key = "date_lang",
            onStep = { _ ->
                val nextLang = if (config.dateLang == "zh") "en" else "zh"
                updateConfig(config.copy(dateLang = nextLang))
            }
        )

        bindOptionRow(
            rowId = R.id.row_date_format,
            valueViewId = R.id.val_date_format,
            key = "date_format",
            onStep = { dir ->
                val list = FlipClockConfig.DATE_FORMAT_PRESETS
                val idx = list.indexOf(config.dateFormat).let { if (it < 0) 0 else it }
                val next = list[(idx + dir + list.size) % list.size]
                updateConfig(config.copy(dateFormat = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_theme,
            valueViewId = R.id.val_theme,
            key = "theme",
            onStep = { dir ->
                val list = ClockTheme.entries
                val idx = list.indexOf(config.theme).coerceAtLeast(0)
                val next = list[(idx + dir + list.size) % list.size]
                updateConfig(config.copy(theme = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_card_scale,
            valueViewId = R.id.val_card_scale,
            key = "card_scale",
            onStep = { dir ->
                val next = stepFloatPreset(FlipClockConfig.CARD_SCALE_PRESETS, config.cardScale, dir)
                updateConfig(config.copy(cardScale = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_text_scale,
            valueViewId = R.id.val_text_scale,
            key = "text_scale",
            onStep = { dir ->
                val next = stepFloatPreset(FlipClockConfig.TEXT_SCALE_PRESETS, config.textScale, dir)
                updateConfig(config.copy(textScale = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_date_scale,
            valueViewId = R.id.val_date_scale,
            key = "date_scale",
            onStep = { dir ->
                val next = stepFloatPreset(FlipClockConfig.DATE_SCALE_PRESETS, config.dateScale, dir)
                updateConfig(config.copy(dateScale = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_wave_interval,
            valueViewId = R.id.val_wave_interval,
            key = "wave_interval",
            onStep = { dir ->
                val list = FlipClockConfig.WAVE_INTERVAL_PRESETS
                val idx = list.indexOf(config.waveIntervalSec).let { if (it < 0) 3 else it }
                val next = list[(idx + dir + list.size) % list.size]
                updateConfig(config.copy(waveIntervalSec = next))
            }
        )

        bindOptionRow(
            rowId = R.id.row_wave_duration,
            valueViewId = R.id.val_wave_duration,
            key = "wave_duration",
            onStep = { dir ->
                val list = FlipClockConfig.WAVE_DURATION_PRESETS
                val idx = list.indexOf(config.waveDurationSec).let { if (it < 0) 2 else it }
                val next = list[(idx + dir + list.size) % list.size]
                updateConfig(config.copy(waveDurationSec = next))
            }
        )

        bindActionRow(R.id.row_reset_defaults) {
            config = ConfigStore.reset(this)
            FlipClockAccessibilityService.onConfigChanged()
            previewClock.updateConfig(config)
            refreshAllValues()
            Toast.makeText(this, R.string.toast_reset_done, Toast.LENGTH_SHORT).show()
        }
    }

    private fun bindActionRow(rowId: Int, onTrigger: () -> Unit) {
        val row = findViewById<View>(rowId)
        row.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) lastFocusedLeftRow = v
        }
        row.setOnClickListener { onTrigger() }
    }

    private fun bindOptionRow(
        rowId: Int,
        valueViewId: Int,
        key: String,
        onStep: (direction: Int) -> Unit
    ) {
        val row = findViewById<View>(rowId)
        valueViews[key] = findViewById(valueViewId)

        row.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) lastFocusedLeftRow = v
        }
        row.setOnClickListener { onStep(1) }
        row.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onStep(-1)
                        return@setOnKeyListener true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onStep(1)
                        return@setOnKeyListener true
                    }
                }
            }
            false
        }
    }

    private fun updateConfig(newConfig: FlipClockConfig) {
        config = newConfig
        ConfigStore.save(this, config)
        FlipClockAccessibilityService.onConfigChanged()
        previewClock.updateConfig(config)
        refreshAllValues()
    }

    private fun refreshAllValues() {
        val isZhUi = Locale.getDefault().language.startsWith("zh")
        valueViews["xiaomi_status"]?.let { tv ->
            val revivalReady = (FlipClockRevivalListener.isConnected ||
                AccessibilityGuardHelper.isNotificationListenerEnabled(this)) &&
                AdbKeepAliveHelper.hasWriteSecureSettingsPermission(this)
            when {
                FlipClockAccessibilityService.isServiceRunning() && revivalReady -> {
                    tv.text = getString(R.string.val_takeover_active_guarded)
                    tv.setTextColor(0xFF7BE082.toInt())
                }
                FlipClockAccessibilityService.isServiceRunning() -> {
                    tv.text = getString(R.string.val_takeover_active)
                    tv.setTextColor(0xFF7BE082.toInt())
                }
                FlipClockAccessibilityService.isServiceEnabledInSettings(this) -> {
                    tv.text = getString(R.string.val_takeover_pending)
                    tv.setTextColor(0xFFFFC857.toInt())
                }
                else -> {
                    tv.text = getString(R.string.val_takeover_inactive)
                    tv.setTextColor(0xFFB8B8B8.toInt())
                }
            }
        }
        valueViews["xiaomi_takeover"]?.text = getString(
            if (config.xiaomiTakeoverEnabled) R.string.val_on else R.string.val_off
        )
        valueViews["idle_timeout"]?.text = when (config.idleTimeoutMin) {
            0 -> getString(R.string.val_idle_follow_tv)
            else -> getString(R.string.val_idle_minutes, config.idleTimeoutMin)
        }
        valueViews["keep_adb"]?.let { tv ->
            when {
                !config.keepAdbEnabled -> {
                    tv.text = getString(R.string.val_off)
                    tv.setTextColor(0xFFB8B8B8.toInt())
                }
                AdbKeepAliveHelper.hasWriteSecureSettingsPermission(this) -> {
                    tv.text = getString(R.string.val_keep_adb_granted)
                    tv.setTextColor(0xFF7BE082.toInt())
                }
                else -> {
                    tv.text = getString(R.string.val_keep_adb_need_grant)
                    tv.setTextColor(0xFFFFC857.toInt())
                }
            }
        }
        valueViews["ampm"]?.text = getString(
            if (config.ampm) R.string.val_12h else R.string.val_24h
        )
        valueViews["show_second"]?.text = getString(
            if (config.showSecond) R.string.val_on else R.string.val_off
        )
        valueViews["show_date"]?.text = getString(
            if (config.showDate) R.string.val_on else R.string.val_off
        )
        valueViews["date_lang"]?.text = if (config.dateLang == "zh") {
            getString(R.string.val_lang_zh)
        } else {
            getString(R.string.val_lang_en)
        }
        valueViews["date_format"]?.text = DateFormatter.format(
            config.dateFormat,
            config.dateLang,
            Calendar.getInstance()
        )
        valueViews["theme"]?.text = if (isZhUi) config.theme.labelZh else config.theme.labelEn
        valueViews["card_scale"]?.text = String.format(Locale.US, "%.0f%%", config.cardScale * 100f)
        valueViews["text_scale"]?.text = String.format(Locale.US, "%.0f%%", config.textScale * 100f)
        valueViews["date_scale"]?.text = String.format(Locale.US, "%.0f%%", config.dateScale * 100f)
        valueViews["wave_interval"]?.text = when (config.waveIntervalSec) {
            0 -> getString(R.string.val_off)
            else -> getString(R.string.val_minutes, config.waveIntervalSec / 60)
        }
        valueViews["wave_duration"]?.text = getString(R.string.val_seconds, config.waveDurationSec)
    }

    private fun openPreview(triggerWave: Boolean) {
        val intent = Intent(this, PreviewActivity::class.java).apply {
            putExtra(PreviewActivity.EXTRA_TRIGGER_WAVE, triggerWave)
        }
        startActivity(intent)
    }

    private fun stepFloatPreset(presets: List<Float>, current: Float, dir: Int): Float {
        var nearestIdx = 0
        var minDiff = Float.MAX_VALUE
        for (i in presets.indices) {
            val diff = kotlin.math.abs(presets[i] - current)
            if (diff < minDiff) {
                minDiff = diff
                nearestIdx = i
            }
        }
        return presets[(nearestIdx + dir + presets.size) % presets.size]
    }
}
