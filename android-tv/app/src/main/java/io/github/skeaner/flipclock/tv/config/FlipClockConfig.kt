package io.github.skeaner.flipclock.tv.config

enum class ClockTheme(
    val id: String,
    val labelZh: String,
    val labelEn: String,
    val backgroundColor: Int,
    val boxColor: Int,
    val textColor: Int,
    val dateColor: Int
) {
    CLASSIC(
        id = "classic",
        labelZh = "经典暗黑",
        labelEn = "Classic Dark",
        backgroundColor = 0xFF000000.toInt(),
        boxColor = 0xFF202020.toInt(),
        textColor = 0xFFD0D0D0.toInt(),
        dateColor = 0xFFD0D0D0.toInt()
    ),
    NIGHT_SOFT(
        id = "night_soft",
        labelZh = "夜间护眼低亮",
        labelEn = "Night Soft",
        backgroundColor = 0xFF000000.toInt(),
        boxColor = 0xFF141414.toInt(),
        textColor = 0xFF909090.toInt(),
        dateColor = 0xFF808080.toInt()
    ),
    HIGH_CONTRAST(
        id = "high_contrast",
        labelZh = "纯白高对比",
        labelEn = "High Contrast",
        backgroundColor = 0xFF000000.toInt(),
        boxColor = 0xFF1D1D1D.toInt(),
        textColor = 0xFFF2F2F2.toInt(),
        dateColor = 0xFFE2E2E2.toInt()
    ),
    WARM_AMBER(
        id = "warm_amber",
        labelZh = "复古暖橙",
        labelEn = "Warm Amber",
        backgroundColor = 0xFF000000.toInt(),
        boxColor = 0xFFFE9A00.toInt(),
        textColor = 0xFF121212.toInt(),
        dateColor = 0xFFFE9A00.toInt()
    );

    companion object {
        fun fromId(id: String?): ClockTheme =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

data class FlipClockConfig(
    val ampm: Boolean = false,
    val showSecond: Boolean = false,
    val showDate: Boolean = true,
    val dateFormat: String = DEFAULT_DATE_FORMAT,
    val dateLang: String = DEFAULT_DATE_LANG,
    val cardScale: Float = 1.0f,
    val textScale: Float = 1.0f,
    val dateScale: Float = 1.0f,
    val theme: ClockTheme = ClockTheme.CLASSIC,
    val waveIntervalSec: Int = 300,
    val waveDurationSec: Int = 8,
    val xiaomiTakeoverEnabled: Boolean = true,
    val idleTimeoutMin: Int = 0,
    val keepAdbEnabled: Boolean = false
) {
    companion object {
        const val DEFAULT_DATE_FORMAT = "yyyy-MM-dd EE"
        const val DEFAULT_DATE_LANG = "zh"

        val DATE_FORMAT_PRESETS = listOf(
            "yyyy-MM-dd EE",
            "yyyy年MM月dd日 EEEE",
            "MM月dd日 EEEE",
            "yyyy/MM/dd EE",
            "EEEE, MMMM d, yyyy",
            "MMM d, yyyy EE"
        )

        val CARD_SCALE_PRESETS = listOf(0.75f, 0.85f, 0.95f, 1.0f, 1.1f)
        val TEXT_SCALE_PRESETS = listOf(0.8f, 0.9f, 1.0f, 1.1f)
        val DATE_SCALE_PRESETS = listOf(0.8f, 1.0f, 1.2f, 1.4f)
        val WAVE_INTERVAL_PRESETS = listOf(0, 60, 180, 300, 600, 900)
        val WAVE_DURATION_PRESETS = listOf(4, 6, 8, 12)
        val IDLE_TIMEOUT_MIN_PRESETS = listOf(0, 3, 5, 10, 15, 30)
    }
}
