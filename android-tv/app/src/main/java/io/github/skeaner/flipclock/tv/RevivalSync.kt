package io.github.skeaner.flipclock.tv

import android.accounts.AbstractAccountAuthenticator
import android.accounts.Account
import android.accounts.AccountAuthenticatorResponse
import android.accounts.AccountManager
import android.app.Service
import android.content.AbstractThreadedSyncAdapter
import android.content.ContentProviderClient
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SyncResult
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import io.github.skeaner.flipclock.tv.core.AccessibilityGuardHelper

/**
 * Fallback revival mechanism using Android's Sync Framework on the `settings` authority.
 *
 * On low-RAM Android TV firmwares (`ro.config.low_ram=true`) where Android refuses to bind
 * NotificationListenerService, SyncManager still binds SyncAdapters after a force-stop
 * whenever SettingsProvider writes occur (including Xiaomi clearing accessibility services
 * or turning off ADB). Nothing is synced over the network; this only restarts FlipClock's
 * process so it can restore its accessibility service and optional ADB setting.
 */
object RevivalSync {
    private const val TAG = "FlipClockRevival"
    private const val AUTHORITY = "settings"
    private const val ACCOUNT_NAME = "FlipClock"

    fun ensure(context: Context) {
        if (!AccessibilityGuardHelper.isUserUnlocked(context)) return
        runCatching {
            val accountType = context.packageName
            val accounts = AccountManager.get(context)
            val account = accounts.getAccountsByType(accountType).firstOrNull()
                ?: Account(ACCOUNT_NAME, accountType).also {
                    if (!accounts.addAccountExplicitly(it, null, null)) return
                    Log.i(TAG, "Registered local sync account for standby revival.")
                }
            if (ContentResolver.getIsSyncable(account, AUTHORITY) <= 0) {
                ContentResolver.setIsSyncable(account, AUTHORITY, 1)
            }
            if (!ContentResolver.getSyncAutomatically(account, AUTHORITY)) {
                ContentResolver.setSyncAutomatically(account, AUTHORITY, true)
            }
        }.onFailure { err ->
            Log.w(TAG, "Could not register RevivalSync account", err)
        }
    }
}

class RevivalSyncService : Service() {
    private val adapter by lazy { Adapter(applicationContext) }

    override fun onBind(intent: Intent?): IBinder = adapter.syncAdapterBinder

    private class Adapter(context: Context) : AbstractThreadedSyncAdapter(context, false) {
        override fun onPerformSync(
            account: Account,
            extras: Bundle,
            authority: String,
            provider: ContentProviderClient,
            syncResult: SyncResult
        ) {
            if (!AccessibilityGuardHelper.isUserUnlocked(context)) return
            val restored = AccessibilityGuardHelper.restoreAllIfConfigured(context)
            if (restored) {
                Log.i("FlipClockRevival", "Revived via SyncAdapter.")
            }
            if (!FlipClockAccessibilityService.isServiceRunning()) {
                Handler(Looper.getMainLooper()).postDelayed({
                    AccessibilityGuardHelper.rebindIfStalled(context)
                }, 5_000L)
            }
        }
    }
}

/** Minimal stub authenticator required by Android's AccountManager for RevivalSync. */
class RevivalAccountService : Service() {
    private val authenticator by lazy { Authenticator(this) }

    override fun onBind(intent: Intent?): IBinder = authenticator.iBinder

    private class Authenticator(context: Context) : AbstractAccountAuthenticator(context) {
        override fun editProperties(
            response: AccountAuthenticatorResponse,
            accountType: String
        ): Bundle? = null

        override fun addAccount(
            response: AccountAuthenticatorResponse,
            accountType: String,
            authTokenType: String?,
            requiredFeatures: Array<out String>?,
            options: Bundle?
        ): Bundle? = null

        override fun confirmCredentials(
            response: AccountAuthenticatorResponse,
            account: Account,
            options: Bundle?
        ): Bundle? = null

        override fun getAuthToken(
            response: AccountAuthenticatorResponse,
            account: Account,
            authTokenType: String,
            options: Bundle?
        ): Bundle? = null

        override fun getAuthTokenLabel(authTokenType: String): String? = null

        override fun updateCredentials(
            response: AccountAuthenticatorResponse,
            account: Account,
            authTokenType: String?,
            options: Bundle?
        ): Bundle? = null

        override fun hasFeatures(
            response: AccountAuthenticatorResponse,
            account: Account,
            features: Array<out String>
        ): Bundle = Bundle().apply {
            putBoolean(AccountManager.KEY_BOOLEAN_RESULT, false)
        }
    }
}
