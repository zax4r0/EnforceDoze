package com.akylas.enforcedoze

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.zax4r0.suite.ipc.HoldRegistry
import dev.zax4r0.suite.ipc.SuiteContract

/**
 * Coordinates zax4r0 suite IPC holds with [ForceDozeService].
 *
 * Holds are stored in a monotonic, TTL-bounded [HoldRegistry] so a crashed peer can never
 * indefinitely suppress Doze or radio management.
 */
object SuiteDozeBridge {
    private const val TAG = "SuiteDozeBridge"

    private val mainHandler = Handler(Looper.getMainLooper())
    private var expiryRunnable: Runnable? = null

    val holdRegistry: HoldRegistry = HoldRegistry(clockMs = { SystemClock.elapsedRealtime() })

    fun scheduleExpiryCheck(context: Context, onCleared: (() -> Unit)? = null) {
        cancelExpiryCheck()
        val delayMs = holdRegistry.nextExpiryDelayMs() ?: return
        val appContext = context.applicationContext
        val runnable = Runnable {
            expiryRunnable = null
            val (activeFlags, nextDelayMs) = holdRegistry.pruneExpired()
            Utils.logToLogcat(
                TAG,
                "Hold expiry check ran: activeFlags=$activeFlags nextExpiryMs=$nextDelayMs",
            )
            if (nextDelayMs != null) {
                scheduleExpiryCheck(appContext, onCleared)
            } else {
                Utils.logToLogcat(TAG, "All suite holds expired")
                if (onCleared != null) {
                    onCleared()
                } else if (!Utils.isScreenOn(appContext)) {
                    AppEventBus.emit(AppEventBus.Event.ReenterDoze)
                }
            }
        }
        expiryRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    fun cancelExpiryCheck() {
        expiryRunnable?.let { mainHandler.removeCallbacks(it) }
        expiryRunnable = null
    }

    fun describeActiveHolds(flag: Int): String =
        holdRegistry.activeEntries()
            .filter { (it.flags and flag) != 0 }
            .joinToString(separator = ", ") { "${it.key.ownerPkg}:${it.key.holdId}(${it.reason})" }
            .ifEmpty { "none" }

    internal fun handleHoldIntent(context: Context, intent: Intent) {
        val ownerPkg = intent.getStringExtra(SuiteContract.Extras.OWNER_PKG)?.takeIf { it.isNotBlank() }
        if (ownerPkg == null) {
            Utils.logToLogcat(TAG, "Ignoring ${intent.action}: missing owner_pkg")
            return
        }
        val holdId = intent.getStringExtra(SuiteContract.Extras.HOLD_ID)?.takeIf { it.isNotBlank() }
        val appContext = context.applicationContext

        when (intent.action) {
            SuiteContract.Actions.HOLD_ACQUIRE -> {
                if (holdId == null) {
                    Utils.logToLogcat(TAG, "Ignoring HOLD_ACQUIRE from $ownerPkg: missing hold_id")
                    return
                }
                val flags = intent.getIntExtra(SuiteContract.Extras.FLAGS, SuiteContract.HoldFlags.DOZE)
                val reason = intent.getStringExtra(SuiteContract.Extras.REASON).orEmpty()
                val rawTtl = intent.getLongExtra(
                    SuiteContract.Extras.TTL_MS,
                    SuiteContract.DEFAULT_HOLD_TTL_MS,
                )
                val clampedTtl = rawTtl.coerceIn(1L, SuiteContract.MAX_HOLD_TTL_MS)
                val entry = holdRegistry.acquire(ownerPkg, holdId, flags, reason, clampedTtl)
                Utils.logToLogcat(
                    TAG,
                    "Hold acquired/refreshed: owner=$ownerPkg id=$holdId flags=$flags " +
                        "ttlMs=$clampedTtl reason='$reason' expiresAt=${entry.expiresAtMs}",
                )
                scheduleExpiryCheck(appContext)
            }

            SuiteContract.Actions.HOLD_RELEASE -> {
                if (holdId != null) {
                    val removed = holdRegistry.release(ownerPkg, holdId)
                    Utils.logToLogcat(
                        TAG,
                        "Hold released: owner=$ownerPkg id=$holdId removed=$removed",
                    )
                } else {
                    val count = holdRegistry.releaseOwner(ownerPkg)
                    Utils.logToLogcat(
                        TAG,
                        "All holds released for owner=$ownerPkg count=$count",
                    )
                }
                val hasRemaining = holdRegistry.nextExpiryDelayMs() != null
                if (hasRemaining) {
                    scheduleExpiryCheck(appContext)
                } else {
                    cancelExpiryCheck()
                    if (!Utils.isScreenOn(appContext)) {
                        AppEventBus.emit(AppEventBus.Event.ReenterDoze)
                    }
                }
            }
        }
    }
}

/**
 * Signature-permission-gated receiver for suite hold acquire/release broadcasts.
 */
class SuiteHoldReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SuiteContract.Actions.HOLD_ACQUIRE,
            SuiteContract.Actions.HOLD_RELEASE,
            -> SuiteDozeBridge.handleHoldIntent(context, intent)
        }
    }
}
