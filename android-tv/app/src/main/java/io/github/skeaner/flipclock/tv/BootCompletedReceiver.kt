package io.github.skeaner.flipclock.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.skeaner.flipclock.tv.config.ConfigStore
import io.github.skeaner.flipclock.tv.core.AdbKeepAliveHelper

/**
 * Restores ADB debugging on TV boot or package update when the user has enabled
 * the optional "Keep ADB Enabled" setting and granted WRITE_SECURE_SETTINGS.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            val cfg = ConfigStore.load(context)
            if (cfg.keepAdbEnabled) {
                AdbKeepAliveHelper.ensureAdbEnabled(context)
            }
        }
    }
}
