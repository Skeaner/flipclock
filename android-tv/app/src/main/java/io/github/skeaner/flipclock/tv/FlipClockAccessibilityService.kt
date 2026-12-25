package io.github.skeaner.flipclock.tv

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.database.ContentObserver
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout
import io.github.skeaner.flipclock.tv.config.ConfigStore
import io.github.skeaner.flipclock.tv.core.AccessibilityGuardHelper
import io.github.skeaner.flipclock.tv.core.AdbKeepAliveHelper
import io.github.skeaner.flipclock.tv.core.FlipClockView
import io.github.skeaner.flipclock.tv.core.XiaomiScreensaverMatcher

/**
 * Xiaomi TV screensaver takeover service.
 *
 * Many Xiaomi TV firmwares (PatchWall / MIUI TV / HyperOS TV) disable Android's native
 * `config_dreamsSupported` so standard `DreamService` screensavers never activate.
 *
 * This service solves that cleanly in two ways:
 * 1. Takeover mode (default): watches `TYPE_WINDOW_STATE_CHANGED` and overlays FlipClock
 *    the instant Xiaomi's built-in screensaver (`com.mitv.screensaver`, etc.) appears—reusing
 *    the TV's own idle & video-playback detection so movies are never interrupted.
 * 2. Optional idle-timeout fallback: if configured (> 0 min), starts FlipClock after N minutes
 *    without remote key input.
 *
 * Uses `TYPE_ACCESSIBILITY_OVERLAY` (API 22+) so it works across Android 5.1..15 without
 * hitting Android 10+ Background Activity Launch (BAL) restrictions or needing extra overlay
 * permissions.
 */
class FlipClockAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "FlipClockTakeover"
        private const val DISMISS_COOLDOWN_MS = 6000L
        private const val CURTAIN_BACK_DELAY_MS = 40L
        private const val CURTAIN_RETRY_BACK_DELAY_MS = 280L
        private const val CURTAIN_REMOVE_AFTER_EXIT_MS = 100L
        private const val CURTAIN_MAX_WAIT_MS = 650L
        private const val MIN_ADB_REENABLE_INTERVAL_MS = 1500L
        private const val MIN_ACCESSIBILITY_HEAL_INTERVAL_MS = 2000L

        @Volatile
        private var activeInstance: FlipClockAccessibilityService? = null

        fun isServiceRunning(): Boolean = activeInstance != null

        fun isServiceEnabledInSettings(context: Context): Boolean {
            return try {
                val enabled = Settings.Secure.getInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
                ) == 1
                if (!enabled) return false
                val services = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ).orEmpty()
                val shortName = "${context.packageName}/.${FlipClockAccessibilityService::class.java.simpleName}"
                val fullName = "${context.packageName}/${FlipClockAccessibilityService::class.java.name}"
                services.split(':').any { it.equals(shortName, ignoreCase = true) || it.equals(fullName, ignoreCase = true) }
            } catch (_: Throwable) {
                false
            }
        }

        fun onConfigChanged() {
            activeInstance?.let { svc ->
                svc.mainHandler.post {
                    svc.refreshIdleTimer()
                    svc.syncAdbKeepAliveState()
                }
            }
        }

        fun showOverlayForTest(): Boolean {
            val svc = activeInstance ?: return false
            svc.mainHandler.post {
                svc.showOverlay(triggeredByXiaomiScreensaver = false)
            }
            return true
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayContainer: FrameLayout? = null
    private var overlayClockView: FlipClockView? = null

    private var showingOverlay = false
    private var dismissingOverlay = false
    private var triggeredByXiaomiScreensaver = false
    private var lastDismissUptimeMs = 0L
    private var consumeNextKeyUpCode: Int? = null
    private var lastForegroundPackage: String? = null
    private var screenOffReceiverRegistered = false
    private var adbObserverRegistered = false
    private var accessibilityObserverRegistered = false
    private var lastAdbRestoreUptimeMs = 0L
    private var lastAccessibilityHealUptimeMs = 0L

    private val curtainSendBackRunnable = Runnable {
        if (!dismissingOverlay) return@Runnable
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private val curtainRetryBackRunnable = Runnable {
        if (!dismissingOverlay) return@Runnable
        val activePkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
        if (XiaomiScreensaverMatcher.isXiaomiScreensaver(activePkg, null, packageName) ||
            XiaomiScreensaverMatcher.isXiaomiScreensaver(lastForegroundPackage, null, packageName)
        ) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        } else {
            finishRemoveOverlay()
        }
    }

    private val curtainRemoveOverlayRunnable = Runnable {
        finishRemoveOverlay()
    }

    private val adbScreenOnCheckRunnable = Runnable {
        ensureAdbIfConfigured(force = false)
    }

    private val adbSettingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            ensureAdbIfConfigured(force = false)
        }

        override fun onChange(selfChange: Boolean) {
            ensureAdbIfConfigured(force = false)
        }
    }

    private val accessibilitySettingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            healAccessibilityIfRemoved()
        }

        override fun onChange(selfChange: Boolean) {
            healAccessibilityIfRemoved()
        }
    }

    private val idleTriggerRunnable = Runnable {
        if (showingOverlay) return@Runnable
        val cfg = ConfigStore.load(this)
        if (cfg.idleTimeoutMin <= 0) return@Runnable
        if (!isScreenInteractive()) return@Runnable
        if (lastForegroundPackage == packageName) {
            refreshIdleTimer()
            return@Runnable
        }
        Log.i(TAG, "Idle timeout (${cfg.idleTimeoutMin} min) reached; showing FlipClock overlay.")
        showOverlay(triggeredByXiaomiScreensaver = false)
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                finishRemoveOverlay()
                mainHandler.removeCallbacks(idleTriggerRunnable)
                mainHandler.removeCallbacks(adbScreenOnCheckRunnable)
            } else if (intent?.action == Intent.ACTION_SCREEN_ON) {
                refreshIdleTimer()
                ensureAdbIfConfigured(force = true)
                // Xiaomi TVs sometimes reset adb_enabled 1-2s after wake-up
                mainHandler.removeCallbacks(adbScreenOnCheckRunnable)
                mainHandler.postDelayed(adbScreenOnCheckRunnable, 2000L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        if (!screenOffReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            registerReceiver(screenOffReceiver, filter)
            screenOffReceiverRegistered = true
        }
        refreshIdleTimer()
        syncAdbKeepAliveState()
        registerAccessibilityObserver()
        RevivalSync.ensure(this)
        Log.i(TAG, "FlipClockAccessibilityService connected.")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString()
        val cls = event.className?.toString()
        if (!pkg.isNullOrEmpty()) {
            lastForegroundPackage = pkg
        }

        val isXiaomiSaver = XiaomiScreensaverMatcher.isXiaomiScreensaver(pkg, cls, packageName)

        // Curtain dismissal phase: wait for the underlying app/home screen to return, then lift curtain
        if (dismissingOverlay) {
            if (!isXiaomiSaver && !pkg.isNullOrEmpty()) {
                mainHandler.removeCallbacks(curtainSendBackRunnable)
                mainHandler.removeCallbacks(curtainRetryBackRunnable)
                mainHandler.removeCallbacks(curtainRemoveOverlayRunnable)
                mainHandler.postDelayed(curtainRemoveOverlayRunnable, CURTAIN_REMOVE_AFTER_EXIT_MS)
            }
            return
        }

        if (pkg == packageName) {
            mainHandler.removeCallbacks(idleTriggerRunnable)
            return
        }

        val cfg = ConfigStore.load(this)
        if (cfg.xiaomiTakeoverEnabled && isXiaomiSaver) {
            val nowMs = SystemClock.uptimeMillis()
            if (nowMs - lastDismissUptimeMs < DISMISS_COOLDOWN_MS) {
                // User just woke up from FlipClock; dismiss any lingering Xiaomi screensaver cleanly
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
            if (!showingOverlay) {
                Log.i(TAG, "Detected Xiaomi screensaver ($pkg/$cls); taking over with FlipClock.")
                showOverlay(triggeredByXiaomiScreensaver = true)
            }
            return
        }

        if (!showingOverlay) {
            refreshIdleTimer()
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false

        if (showingOverlay) {
            // Allow Power key to pass through to TV so user can still turn off the TV
            if (event.keyCode == KeyEvent.KEYCODE_POWER) {
                if (event.action == KeyEvent.ACTION_DOWN) {
                    finishRemoveOverlay()
                }
                return false
            }

            if (dismissingOverlay) {
                // Consume duplicate/bounce key events while curtain is finishing dismissal
                return true
            }

            if (event.action == KeyEvent.ACTION_DOWN) {
                consumeNextKeyUpCode = event.keyCode
                dismissOverlay(dismissUnderlyingXiaomi = triggeredByXiaomiScreensaver)
                return true
            }
            if (event.action == KeyEvent.ACTION_UP && consumeNextKeyUpCode == event.keyCode) {
                consumeNextKeyUpCode = null
                return true
            }
            return true
        }

        // Consume the trailing KEY_UP right after wake-up so the home screen ignores it
        if (event.action == KeyEvent.ACTION_UP && consumeNextKeyUpCode == event.keyCode) {
            consumeNextKeyUpCode = null
            return true
        }

        if (event.action == KeyEvent.ACTION_DOWN) {
            refreshIdleTimer()
        }
        return false
    }

    override fun onInterrupt() {
        finishRemoveOverlay()
    }

    override fun onDestroy() {
        finishRemoveOverlay()
        unregisterAdbObserver()
        unregisterAccessibilityObserver()
        mainHandler.removeCallbacksAndMessages(null)
        if (screenOffReceiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            screenOffReceiverRegistered = false
        }
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    private fun registerAccessibilityObserver() {
        if (accessibilityObserverRegistered) return
        val uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return
        runCatching {
            contentResolver.registerContentObserver(uri, false, accessibilitySettingsObserver)
            accessibilityObserverRegistered = true
        }
    }

    private fun unregisterAccessibilityObserver() {
        if (!accessibilityObserverRegistered) return
        runCatching { contentResolver.unregisterContentObserver(accessibilitySettingsObserver) }
        accessibilityObserverRegistered = false
    }

    private fun healAccessibilityIfRemoved() {
        if (AccessibilityGuardHelper.isIntentionalRebindInProgress()) return
        if (!isScreenInteractive()) return
        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastAccessibilityHealUptimeMs < MIN_ACCESSIBILITY_HEAL_INTERVAL_MS) return
        if (!isServiceEnabledInSettings(this)) {
            lastAccessibilityHealUptimeMs = nowMs
            AccessibilityGuardHelper.ensureAccessibilityEnabled(this)
        }
    }

    private fun syncAdbKeepAliveState() {
        val cfg = ConfigStore.load(this)
        if (cfg.keepAdbEnabled) {
            registerAdbObserver()
            ensureAdbIfConfigured(force = true)
        } else {
            unregisterAdbObserver()
        }
    }

    private fun registerAdbObserver() {
        if (adbObserverRegistered) return
        val uri = Settings.Global.getUriFor(Settings.Global.ADB_ENABLED) ?: return
        runCatching {
            contentResolver.registerContentObserver(uri, false, adbSettingsObserver)
            adbObserverRegistered = true
        }
    }

    private fun unregisterAdbObserver() {
        if (!adbObserverRegistered) return
        runCatching { contentResolver.unregisterContentObserver(adbSettingsObserver) }
        adbObserverRegistered = false
    }

    private fun ensureAdbIfConfigured(force: Boolean) {
        val cfg = ConfigStore.load(this)
        if (!cfg.keepAdbEnabled) return
        if (AdbKeepAliveHelper.isAdbEnabled(this)) return

        val nowMs = SystemClock.uptimeMillis()
        if (!force && nowMs - lastAdbRestoreUptimeMs < MIN_ADB_REENABLE_INTERVAL_MS) {
            return
        }
        lastAdbRestoreUptimeMs = nowMs
        AdbKeepAliveHelper.ensureAdbEnabled(this)
    }

    private fun refreshIdleTimer() {
        mainHandler.removeCallbacks(idleTriggerRunnable)
        if (showingOverlay) return
        val cfg = ConfigStore.load(this)
        if (cfg.idleTimeoutMin > 0 && isScreenInteractive()) {
            mainHandler.postDelayed(idleTriggerRunnable, cfg.idleTimeoutMin * 60_000L)
        }
    }

    private fun isScreenInteractive(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return true
        return pm.isInteractive
    }

    private fun showOverlay(triggeredByXiaomiScreensaver: Boolean) {
        if (showingOverlay) return
        mainHandler.removeCallbacks(idleTriggerRunnable)

        // API 21 fallback (TYPE_ACCESSIBILITY_OVERLAY was introduced in API 22)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP_MR1) {
            launchFallbackActivity()
            return
        }

        val wm = windowManager ?: (getSystemService(WINDOW_SERVICE) as? WindowManager) ?: return
        windowManager = wm
        val cfg = ConfigStore.load(this)

        val clockView = FlipClockView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            updateConfig(cfg)
        }

        val container = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && event.action == KeyEvent.ACTION_DOWN) {
                    if (event.keyCode == KeyEvent.KEYCODE_POWER) {
                        finishRemoveOverlay()
                        return false
                    }
                    if (dismissingOverlay) return true
                    consumeNextKeyUpCode = event.keyCode
                    dismissOverlay(dismissUnderlyingXiaomi = this@FlipClockAccessibilityService.triggeredByXiaomiScreensaver)
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(cfg.theme.backgroundColor)
            isFocusable = true
            isFocusableInTouchMode = true
            addView(clockView)
        }

        @Suppress("DEPRECATION")
        container.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )

        val params = buildOverlayLayoutParams(withOrientation = true, focusable = true)
        val added = runCatching {
            wm.addView(container, params)
            true
        }.getOrElse { firstErr ->
            Log.w(TAG, "addView with orientation failed, retrying without orientation", firstErr)
            runCatching {
                wm.addView(container, buildOverlayLayoutParams(withOrientation = false, focusable = true))
                true
            }.getOrElse { secondErr ->
                Log.e(TAG, "Failed to attach TYPE_ACCESSIBILITY_OVERLAY", secondErr)
                false
            }
        }

        if (!added) {
            clockView.release()
            launchFallbackActivity()
            return
        }

        this.triggeredByXiaomiScreensaver = triggeredByXiaomiScreensaver
        this.dismissingOverlay = false
        overlayContainer = container
        overlayClockView = clockView
        showingOverlay = true
        container.requestFocus()
        clockView.start(triggerWaveImmediately = false)
    }

    @Suppress("DEPRECATION")
    private fun buildOverlayLayoutParams(
        withOrientation: Boolean,
        focusable: Boolean
    ): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_FULLSCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        if (!focusable) {
            flags = flags or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }

        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.OPAQUE
        ).apply {
            if (withOrientation) {
                screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        }
    }

    /**
     * Two-stage curtain dismissal:
     * When FlipClock took over Xiaomi's built-in screensaver, keep the opaque FlipClock overlay
     * visually covering the screen (as non-focusable) while sending GLOBAL_ACTION_BACK to close
     * the underlying Xiaomi screensaver, and only lift the overlay once the real home screen/app
     * returns. This eliminates the flash of Xiaomi's stock screensaver on exit.
     */
    private fun dismissOverlay(dismissUnderlyingXiaomi: Boolean) {
        if (!showingOverlay || dismissingOverlay) return

        val wasXiaomiTriggered = triggeredByXiaomiScreensaver
        lastDismissUptimeMs = SystemClock.uptimeMillis()

        if (!dismissUnderlyingXiaomi || !wasXiaomiTriggered) {
            finishRemoveOverlay()
            return
        }

        val container = overlayContainer
        if (container == null) {
            finishRemoveOverlay()
            return
        }

        dismissingOverlay = true
        overlayClockView?.stop()

        // Release focus to the underlying Xiaomi screensaver while keeping FlipClock visually on top
        val updated = runCatching {
            windowManager?.updateViewLayout(
                container,
                buildOverlayLayoutParams(withOrientation = true, focusable = false)
            )
            true
        }.getOrElse {
            runCatching {
                windowManager?.updateViewLayout(
                    container,
                    buildOverlayLayoutParams(withOrientation = false, focusable = false)
                )
                true
            }.getOrDefault(false)
        }

        if (!updated) {
            // Fallback: remove immediately then dismiss Xiaomi screensaver
            finishRemoveOverlay()
            mainHandler.postDelayed({ performGlobalAction(GLOBAL_ACTION_BACK) }, 60L)
            return
        }

        mainHandler.removeCallbacks(curtainSendBackRunnable)
        mainHandler.removeCallbacks(curtainRetryBackRunnable)
        mainHandler.removeCallbacks(curtainRemoveOverlayRunnable)

        mainHandler.postDelayed(curtainSendBackRunnable, CURTAIN_BACK_DELAY_MS)
        mainHandler.postDelayed(curtainRetryBackRunnable, CURTAIN_RETRY_BACK_DELAY_MS)
        mainHandler.postDelayed(curtainRemoveOverlayRunnable, CURTAIN_MAX_WAIT_MS)
    }

    private fun finishRemoveOverlay() {
        mainHandler.removeCallbacks(curtainSendBackRunnable)
        mainHandler.removeCallbacks(curtainRetryBackRunnable)
        mainHandler.removeCallbacks(curtainRemoveOverlayRunnable)

        if (!showingOverlay && overlayContainer == null) {
            dismissingOverlay = false
            return
        }

        showingOverlay = false
        dismissingOverlay = false
        triggeredByXiaomiScreensaver = false
        lastDismissUptimeMs = SystemClock.uptimeMillis()

        overlayClockView?.release()
        overlayClockView = null

        val container = overlayContainer
        overlayContainer = null
        if (container != null) {
            runCatching { windowManager?.removeViewImmediate(container) }
        }

        refreshIdleTimer()
    }

    private fun launchFallbackActivity() {
        val intent = Intent(this, PreviewActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(PreviewActivity.EXTRA_SCREENSAVER_MODE, true)
        }
        runCatching { startActivity(intent) }
    }
}
