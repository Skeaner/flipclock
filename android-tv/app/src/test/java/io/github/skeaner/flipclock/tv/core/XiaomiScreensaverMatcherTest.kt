package io.github.skeaner.flipclock.tv.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XiaomiScreensaverMatcherTest {

    @Test
    fun matchesDedicatedXiaomiScreensaverPackages() {
        assertTrue(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.mitv.screensaver",
                "com.mitv.screensaver.MainActivity",
                "io.github.skeaner.flipclock.tv"
            )
        )
        assertTrue(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.xiaomi.mibox.lockscreen",
                null,
                "io.github.skeaner.flipclock.tv"
            )
        )
        assertTrue(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.xiaomi.mitv.hyper.screensaver",
                "com.xiaomi.mitv.hyper.screensaver.DreamActivity",
                "io.github.skeaner.flipclock.tv"
            )
        )
    }

    @Test
    fun matchesGalleryOnlyForScreensaverClasses() {
        assertTrue(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.xiaomi.tv.gallery",
                "com.xiaomi.tv.gallery.ScreenSaverActivity",
                "io.github.skeaner.flipclock.tv"
            )
        )
        assertFalse(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.xiaomi.tv.gallery",
                "com.xiaomi.tv.gallery.AlbumBrowserActivity",
                "io.github.skeaner.flipclock.tv"
            )
        )
    }

    @Test
    fun ignoresSelfAndNormalApps() {
        assertFalse(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "io.github.skeaner.flipclock.tv",
                "io.github.skeaner.flipclock.tv.PreviewActivity",
                "io.github.skeaner.flipclock.tv"
            )
        )
        assertFalse(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(
                "com.mitv.tvhome",
                "com.mitv.tvhome.MainActivityUserMode",
                "io.github.skeaner.flipclock.tv"
            )
        )
        assertFalse(
            XiaomiScreensaverMatcher.isXiaomiScreensaver(null, null, "io.github.skeaner.flipclock.tv")
        )
    }
}
