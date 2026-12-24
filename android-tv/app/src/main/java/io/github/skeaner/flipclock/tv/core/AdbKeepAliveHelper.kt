package io.github.skeaner.flipclock.tv.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log

/**
 * Helper to keep Android ADB debugging enabled when the user explicitly turns on
 * the feature and grants `android.permission.WRITE_SECURE_SETTINGS` via ADB.
 */
object AdbKeepAliveHelper {
    private const val TAG = "FlipClockAdb"

    fun hasWriteSecureSettingsPermission(context: Context): Boolean {
        return context.checkCallingOrSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun isAdbEnabled(context: Context): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
    }

    /**
     * Ensures `development_settings_enabled` and `adb_enabled` are both set to 1.
     * Returns true if ADB is enabled after this call, false if permission is missing or writing failed.
     */
    fun ensureAdbEnabled(context: Context): Boolean {
        if (!hasWriteSecureSettingsPermission(context)) {
            Log.w(TAG, "WRITE_SECURE_SETTINGS not granted; cannot re-enable ADB.")
            return false
        }
        return runCatching {
            val cr = context.contentResolver
            val devEnabled = Settings.Global.getInt(
                cr,
                Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
                0
            )
            if (devEnabled != 1) {
                Settings.Global.putInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
            }
            val adbEnabled = Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED, 0)
            if (adbEnabled != 1) {
                Settings.Global.putInt(cr, Settings.Global.ADB_ENABLED, 1)
                Log.i(TAG, "Re-enabled Settings.Global.ADB_ENABLED=1.")
            }
            isAdbEnabled(context)
        }.onFailure { err ->
            Log.e(TAG, "Failed to update ADB_ENABLED setting", err)
        }.getOrDefault(false)
    }
}
