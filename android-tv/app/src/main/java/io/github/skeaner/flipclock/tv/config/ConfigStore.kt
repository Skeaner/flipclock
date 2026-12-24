package io.github.skeaner.flipclock.tv.config

import android.content.Context

object ConfigStore {
    private const val PREFS_NAME = "flipclock_tv_prefs"

    private const val KEY_AMPM = "ampm"
    private const val KEY_SHOW_SECOND = "show_second"
    private const val KEY_SHOW_DATE = "show_date"
    private const val KEY_DATE_FORMAT = "date_format"
    private const val KEY_DATE_LANG = "date_lang"
    private const val KEY_CARD_SCALE = "card_scale"
    private const val KEY_TEXT_SCALE = "text_scale"
    private const val KEY_DATE_SCALE = "date_scale"
    private const val KEY_THEME_ID = "theme_id"
    private const val KEY_WAVE_INTERVAL = "wave_interval"
    private const val KEY_WAVE_DURATION = "wave_duration"
    private const val KEY_XIAOMI_TAKEOVER = "xiaomi_takeover"
    private const val KEY_IDLE_TIMEOUT_MIN = "idle_timeout_min"
    private const val KEY_KEEP_ADB_ENABLED = "keep_adb_enabled"

    fun load(context: Context): FlipClockConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return FlipClockConfig(
            ampm = prefs.getBoolean(KEY_AMPM, false),
            showSecond = prefs.getBoolean(KEY_SHOW_SECOND, false),
            showDate = prefs.getBoolean(KEY_SHOW_DATE, true),
            dateFormat = prefs.getString(KEY_DATE_FORMAT, FlipClockConfig.DEFAULT_DATE_FORMAT)
                ?: FlipClockConfig.DEFAULT_DATE_FORMAT,
            dateLang = prefs.getString(KEY_DATE_LANG, FlipClockConfig.DEFAULT_DATE_LANG)
                ?: FlipClockConfig.DEFAULT_DATE_LANG,
            cardScale = prefs.getFloat(KEY_CARD_SCALE, 1.0f).coerceIn(0.5f, 1.3f),
            textScale = prefs.getFloat(KEY_TEXT_SCALE, 1.0f).coerceIn(0.5f, 1.3f),
            dateScale = prefs.getFloat(KEY_DATE_SCALE, 1.0f).coerceIn(0.5f, 2.0f),
            theme = ClockTheme.fromId(prefs.getString(KEY_THEME_ID, ClockTheme.CLASSIC.id)),
            waveIntervalSec = prefs.getInt(KEY_WAVE_INTERVAL, 300).coerceAtLeast(0),
            waveDurationSec = prefs.getInt(KEY_WAVE_DURATION, 8).coerceAtLeast(2),
            xiaomiTakeoverEnabled = prefs.getBoolean(KEY_XIAOMI_TAKEOVER, true),
            idleTimeoutMin = prefs.getInt(KEY_IDLE_TIMEOUT_MIN, 0).coerceAtLeast(0),
            keepAdbEnabled = prefs.getBoolean(KEY_KEEP_ADB_ENABLED, false)
        )
    }

    fun save(context: Context, config: FlipClockConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AMPM, config.ampm)
            .putBoolean(KEY_SHOW_SECOND, config.showSecond)
            .putBoolean(KEY_SHOW_DATE, config.showDate)
            .putString(KEY_DATE_FORMAT, config.dateFormat)
            .putString(KEY_DATE_LANG, config.dateLang)
            .putFloat(KEY_CARD_SCALE, config.cardScale)
            .putFloat(KEY_TEXT_SCALE, config.textScale)
            .putFloat(KEY_DATE_SCALE, config.dateScale)
            .putString(KEY_THEME_ID, config.theme.id)
            .putInt(KEY_WAVE_INTERVAL, config.waveIntervalSec.coerceAtLeast(0))
            .putInt(KEY_WAVE_DURATION, config.waveDurationSec.coerceAtLeast(2))
            .putBoolean(KEY_XIAOMI_TAKEOVER, config.xiaomiTakeoverEnabled)
            .putInt(KEY_IDLE_TIMEOUT_MIN, config.idleTimeoutMin.coerceAtLeast(0))
            .putBoolean(KEY_KEEP_ADB_ENABLED, config.keepAdbEnabled)
            .apply()
    }

    fun reset(context: Context): FlipClockConfig {
        val defaults = FlipClockConfig()
        save(context, defaults)
        return defaults
    }
}
