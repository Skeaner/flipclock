package io.github.skeaner.flipclock.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.skeaner.flipclock.tv.core.AccessibilityGuardHelper

/**
 * Restores FlipClock's accessibility takeover service, optional ADB debugging,
 * and SyncAdapter revival registration on TV boot or package update.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            if (AccessibilityGuardHelper.isUserUnlocked(context)) {
                RevivalSync.ensure(context)
                AccessibilityGuardHelper.restoreAllIfConfigured(context)
            }
        }
    }
}
