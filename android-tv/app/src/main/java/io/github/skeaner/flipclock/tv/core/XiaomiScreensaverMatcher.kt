package io.github.skeaner.flipclock.tv.core

import java.util.Locale

/**
 * Identifies Xiaomi TV (MIUI TV / PatchWall / HyperOS TV) built-in screensaver
 * and lockscreen windows so FlipClockAccessibilityService can seamlessly take over
 * while never interrupting normal apps or video playback.
 */
object XiaomiScreensaverMatcher {

    private val DEDICATED_SCREENSAVER_PACKAGES = setOf(
        "com.mitv.screensaver",
        "com.xiaomi.mibox.lockscreen",
        "com.xiaomi.mitv.hyper.screensaver",
        "com.xiaomi.mitv.screensaver",
        "com.mitv.dream",
        "com.xiaomi.tv.screensaver"
    )

    private val GALLERY_PACKAGES = setOf(
        "com.xiaomi.tv.gallery",
        "com.mitv.gallery"
    )

    private val GALLERY_SCREENSAVER_CLASS_KEYWORDS = listOf(
        "screensaver",
        "dream",
        "lockscreen",
        "ambient",
        "slideshow",
        "wallpaper"
    )

    fun isXiaomiScreensaver(
        packageName: String?,
        className: String?,
        selfPackageName: String? = null
    ): Boolean {
        val pkg = packageName?.trim()?.lowercase(Locale.US) ?: return false
        if (pkg.isEmpty()) return false
        if (!selfPackageName.isNullOrEmpty() && pkg == selfPackageName.lowercase(Locale.US)) {
            return false
        }
        if (pkg in DEDICATED_SCREENSAVER_PACKAGES) {
            return true
        }
        if (pkg in GALLERY_PACKAGES) {
            val cls = className?.trim()?.lowercase(Locale.US).orEmpty()
            return GALLERY_SCREENSAVER_CLASS_KEYWORDS.any { cls.contains(it) }
        }
        return false
    }
}
