package io.github.skeaner.flipclock.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.util.Log
import io.github.skeaner.flipclock.tv.core.AccessibilityGuardHelper

/**
 * Companion NotificationListenerService that revives FlipClock after Xiaomi TV standby force-stops.
 *
 * Xiaomi TVs force-stop third-party apps when entering standby, which causes Android to remove
 * the app's AccessibilityService from `enabled_accessibility_services`. Unlike accessibility
 * services, Android preserves NotificationListenerService approval across force-stops and rebinds
 * it automatically. This listener never reads or modifies any notifications—it only restores
 * FlipClock's AccessibilityService (preserving XiaoAI and other services) and optional ADB guard.
 */
class FlipClockRevivalListener : NotificationListenerService() {

    companion object {
        private const val TAG = "FlipClockRevival"
        private val RETRY_DELAYS_MS = longArrayOf(5_000L, 5_000L, 10_000L, 15_000L, 30_000L, 60_000L)

        @Volatile
        var isConnected: Boolean = false
            private set
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var destroyed = false
    private var recovering = false
    private var attempt = 0
    private var receiverRegistered = false

    private val checkRunnable = Runnable { runRecoveryCheck() }

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_UNLOCKED -> startRecovery("user unlocked")
                Intent.ACTION_SCREEN_ON -> {
                    if (AccessibilityGuardHelper.isUserUnlocked(this@FlipClockRevivalListener)) {
                        AccessibilityGuardHelper.restoreAllIfConfigured(this@FlipClockRevivalListener)
                    }
                    startRecovery("screen on")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    addAction(Intent.ACTION_USER_UNLOCKED)
                }
            }
            runCatching {
                registerReceiver(systemEventReceiver, filter)
                receiverRegistered = true
            }
        }
        startRecovery("listener created")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        if (destroyed) return
        isConnected = true
        Log.i(TAG, "RevivalListener connected.")
        if (AccessibilityGuardHelper.isUserUnlocked(this)) {
            RevivalSync.ensure(this)
            AccessibilityGuardHelper.restoreAllIfConfigured(this)
        }
        startRecovery("listener connected")
    }

    override fun onListenerDisconnected() {
        isConnected = false
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        destroyed = true
        isConnected = false
        recovering = false
        mainHandler.removeCallbacks(checkRunnable)
        if (receiverRegistered) {
            runCatching { unregisterReceiver(systemEventReceiver) }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    private fun startRecovery(reason: String) {
        if (destroyed) return
        recovering = true
        attempt = 0
        mainHandler.removeCallbacks(checkRunnable)
        Log.i(TAG, "Starting recovery checks ($reason).")
        mainHandler.postDelayed(checkRunnable, RETRY_DELAYS_MS[0])
    }

    private fun runRecoveryCheck() {
        if (destroyed || !recovering) return
        if (AccessibilityGuardHelper.isUserUnlocked(this)) {
            RevivalSync.ensure(this)
            AccessibilityGuardHelper.restoreAllIfConfigured(this)
            if (FlipClockAccessibilityService.isServiceRunning()) {
                recovering = false
                Log.i(TAG, "Recovery succeeded: FlipClockAccessibilityService is running.")
                return
            }
            AccessibilityGuardHelper.rebindIfStalled(this)
        }

        attempt++
        if (attempt >= RETRY_DELAYS_MS.size) {
            recovering = false
            return
        }
        mainHandler.postDelayed(checkRunnable, RETRY_DELAYS_MS[attempt])
    }
}
