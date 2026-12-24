package io.github.skeaner.flipclock.tv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityGuardHelperTest {

    private val shortName = "io.github.skeaner.flipclock.tv/.FlipClockAccessibilityService"
    private val fullName = "io.github.skeaner.flipclock.tv/io.github.skeaner.flipclock.tv.FlipClockAccessibilityService"
    private val xiaoAi = "com.xiaomi.voicecontrol/.VoiceAccessibilityService"
    private val karaoke = "com.xiaomi.mitv.karaoke.service/com.loostone.puremic.voice.service.accessibility.PuremicKeyService"

    @Test
    fun appendsPreservingXiaoAiAndOtherServices() {
        val existing = "$xiaoAi:$karaoke"
        val updated = AccessibilityGuardHelper.appendServiceIfMissing(existing, fullName, shortName, fullName)
        assertEquals("$xiaoAi:$karaoke:$fullName", updated)
    }

    @Test
    fun appendsCleanlyWhenNullOrEmpty() {
        assertEquals(fullName, AccessibilityGuardHelper.appendServiceIfMissing(null, fullName, shortName, fullName))
        assertEquals(fullName, AccessibilityGuardHelper.appendServiceIfMissing("null", fullName, shortName, fullName))
        assertEquals(fullName, AccessibilityGuardHelper.appendServiceIfMissing("  ", fullName, shortName, fullName))
    }

    @Test
    fun returnsNullWhenAlreadyPresentAsShortOrFullName() {
        assertNull(AccessibilityGuardHelper.appendServiceIfMissing("$xiaoAi:$shortName", fullName, shortName, fullName))
        assertNull(AccessibilityGuardHelper.appendServiceIfMissing("$xiaoAi:$fullName:$karaoke", fullName, shortName, fullName))
        assertTrue(AccessibilityGuardHelper.containsService("$xiaoAi:$shortName", shortName, fullName))
        assertTrue(AccessibilityGuardHelper.containsService(fullName, shortName, fullName))
        assertFalse(AccessibilityGuardHelper.containsService("$xiaoAi:$karaoke", shortName, fullName))
    }

    @Test
    fun removesOnlyFlipClockPreservingAllOtherServices() {
        val combined = "$xiaoAi:$fullName:$karaoke"
        assertEquals("$xiaoAi:$karaoke", AccessibilityGuardHelper.removeService(combined, shortName, fullName))
        assertEquals(xiaoAi, AccessibilityGuardHelper.removeService("$xiaoAi:$shortName", shortName, fullName))
        assertEquals("", AccessibilityGuardHelper.removeService(shortName, shortName, fullName))
    }
}
