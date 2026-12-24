package io.github.skeaner.flipclock.tv.core

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import io.github.skeaner.flipclock.tv.FlipClockAccessibilityService
import io.github.skeaner.flipclock.tv.FlipClockRevivalListener
import io.github.skeaner.flipclock.tv.config.ConfigStore

/**
 * Safely restores FlipClock's AccessibilityService (without ever overwriting Xiaomi's
 * XiaoAI voice service, Karaoke service, aerial-tv, or any other enabled service) and
 * rebinds stalled services after Xiaomi TV standby force-stops.
 */
object AccessibilityGuardHelper {
    private const val TAG = "FlipClockRevival"
    private const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"
    private const val STALLED_REBIND_GAP_MS = 30_000L
    private const val REBIND_WRITE_DELAY_MS = 1_500L

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    @Volatile
    private var lastStalledRebindUptimeMs = Long.MIN_VALUE / 2

    @Volatile
    private var intentionalRebindUntilUptimeMs = 0L

    fun isIntentionalRebindInProgress(): Boolean =
        SystemClock.uptimeMillis() < intentionalRebindUntilUptimeMs

    fun isUserUnlocked(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true
        return runCatching {
            val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
            um?.isUserUnlocked ?: true
        }.getOrDefault(true)
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return runCatching {
            val raw = Settings.Secure.getString(context.contentResolver, ENABLED_NOTIFICATION_LISTENERS)
            val shortName = "${context.packageName}/.${FlipClockRevivalListener::class.java.simpleName}"
            val fullName = "${context.packageName}/${FlipClockRevivalListener::class.java.name}"
            containsService(raw, shortName, fullName)
        }.getOrDefault(false)
    }

    /**
     * Restores both optional ADB keep-alive and Xiaomi TV accessibility takeover if enabled.
     * Returns true if FlipClock's accessibility service had to be written back into settings.
     */
    fun restoreAllIfConfigured(context: Context): Boolean {
        if (!isUserUnlocked(context)) return false
        val cfg = ConfigStore.load(context)
        if (cfg.keepAdbEnabled) {
            AdbKeepAliveHelper.ensureAdbEnabled(context)
        }
        return if (cfg.xiaomiTakeoverEnabled) {
            ensureAccessibilityEnabled(context)
        } else {
            false
        }
    }

    /**
     * Ensures FlipClockAccessibilityService is present in `enabled_accessibility_services`
     * (preserving all existing services) and `accessibility_enabled` is 1.
     * Returns true if the service was missing and successfully added back.
     */
    fun ensureAccessibilityEnabled(context: Context): Boolean {
        if (!isUserUnlocked(context)) return false
        val cfg = ConfigStore.load(context)
        if (!cfg.xiaomiTakeoverEnabled) return false
        if (!AdbKeepAliveHelper.hasWriteSecureSettingsPermission(context)) return false

        val shortName = "${context.packageName}/.${FlipClockAccessibilityService::class.java.simpleName}"
        val fullName = ComponentName(context, FlipClockAccessibilityService::class.java).flattenToString()
        val resolver = context.contentResolver

        return runCatching {
            val current = Settings.Secure.getString(
                resolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            val updated = appendServiceIfMissing(current, fullName, shortName, fullName)
            var changed = false
            if (updated != null) {
                Settings.Secure.putString(
                    resolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    updated
                )
                changed = true
                Log.i(TAG, "Restored FlipClockAccessibilityService into enabled_accessibility_services.")
            }
            val enabledFlag = Settings.Secure.getInt(
                resolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            )
            if (enabledFlag != 1) {
                Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                changed = true
            }
            changed
        }.onFailure { err ->
            Log.w(TAG, "Failed to restore accessibility service", err)
        }.getOrDefault(false)
    }

    /**
     * Handles the case where FlipClockAccessibilityService is listed in settings yet Android
     * failed to bind it (stalled after standby or update): removes only FlipClock, waits 1.5s
     * so Android does not coalesce writes, then re-appends it while preserving any other services.
     */
    fun rebindIfStalled(context: Context) {
        if (FlipClockAccessibilityService.isServiceRunning()) return
        if (!isUserUnlocked(context)) return
        val cfg = ConfigStore.load(context)
        if (!cfg.xiaomiTakeoverEnabled) return
        if (!AdbKeepAliveHelper.hasWriteSecureSettingsPermission(context)) return

        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastStalledRebindUptimeMs < STALLED_REBIND_GAP_MS) return

        val shortName = "${context.packageName}/.${FlipClockAccessibilityService::class.java.simpleName}"
        val fullName = ComponentName(context, FlipClockAccessibilityService::class.java).flattenToString()
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver

        val current = runCatching {
            Settings.Secure.getString(resolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        }.getOrNull()

        if (!containsService(current, shortName, fullName)) {
            ensureAccessibilityEnabled(appContext)
            return
        }

        lastStalledRebindUptimeMs = nowMs
        intentionalRebindUntilUptimeMs = nowMs + REBIND_WRITE_DELAY_MS + 2_000L

        runCatching {
            val withoutMe = removeService(current, shortName, fullName)
            Settings.Secure.putString(
                resolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                withoutMe
            )
            Log.i(TAG, "Accessibility service was listed but unbound; cycling to force rebind.")
            mainHandler.postDelayed({
                runCatching {
                    val latest = Settings.Secure.getString(
                        resolver,
                        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                    )
                    val restored = appendServiceIfMissing(latest, fullName, shortName, fullName)
                    if (restored != null) {
                        Settings.Secure.putString(
                            resolver,
                            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                            restored
                        )
                    }
                    Settings.Secure.putInt(resolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                }.onFailure { err ->
                    Log.w(TAG, "Failed second write of stalled rebind", err)
                }
            }, REBIND_WRITE_DELAY_MS)
        }.onFailure { err ->
            Log.w(TAG, "Failed first write of stalled rebind", err)
        }
    }

    // Pure Kotlin helpers (JVM unit-testable without Android framework)

    internal fun containsService(existing: String?, shortName: String, fullName: String): Boolean {
        if (existing.isNullOrBlank()) return false
        return existing.split(':').any { entry ->
            val trimmed = entry.trim()
            trimmed.equals(shortName, ignoreCase = true) || trimmed.equals(fullName, ignoreCase = true)
        }
    }

    /**
     * Returns the updated colon-separated string with [targetEntry] appended, or null if
     * already present (either as [shortName] or [fullName]).
     */
    internal fun appendServiceIfMissing(
        existing: String?,
        targetEntry: String,
        shortName: String,
        fullName: String
    ): String? {
        if (containsService(existing, shortName, fullName)) return null
        val kept = existing.orEmpty()
            .split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        return (kept + targetEntry).joinToString(":")
    }

    internal fun removeService(existing: String?, shortName: String, fullName: String): String {
        if (existing.isNullOrBlank()) return ""
        return existing.split(':')
            .map { it.trim() }
            .filter { entry ->
                entry.isNotEmpty() &&
                    !entry.equals("null", ignoreCase = true) &&
                    !entry.equals(shortName, ignoreCase = true) &&
                    !entry.equals(fullName, ignoreCase = true)
            }
            .joinToString(":")
    }
}
