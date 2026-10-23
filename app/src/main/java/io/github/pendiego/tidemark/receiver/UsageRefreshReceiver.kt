package io.github.pendiego.tidemark.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.pendiego.tidemark.data.UsageRefreshManager
import io.github.pendiego.tidemark.data.UsageRefreshScheduler
import io.github.pendiego.tidemark.data.UsageResetWatcher

/** Periodic refresh, the renewal alarm (see UsageResetWatcher) and boot all land here. */
class UsageRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        Thread {
            try {
                // Renewal alerts come from stored data and must not wait on the network: a slow or
                // offline refresh below could outlive the broadcast deadline. Also drops windows of
                // removed accounts and (after boot) re-arms the renewal alarm.
                try {
                    UsageResetWatcher(context).check()
                } catch (e: Exception) {
                    Log.w(TAG, "Renewal check failed", e)
                }
                val manager = UsageRefreshManager(context)
                val scheduler = UsageRefreshScheduler(context)
                if (!manager.hasAnyAccount()) {
                    scheduler.cancel()
                } else {
                    // Alarms do not survive a reboot; this re-arms the refresh chain.
                    try {
                        // Its own renewal check afterwards sees the fresh windows; nothing is announced twice.
                        manager.refreshIfStale(force = false)
                    } catch (e: Exception) {
                        Log.w(TAG, "Background refresh failed", e)
                    }
                    // Always reschedule so one failed refresh does not end the alarm chain.
                    scheduler.scheduleNext()
                }
            } catch (e: Exception) {
                // An uncaught throw here would kill the app process from this worker thread.
                Log.w(TAG, "Refresh receiver failed", e)
            } finally {
                pendingResult.finish()
            }
        }.start()
    }

    private companion object {
        const val TAG = "UsageRefreshReceiver"
    }
}
