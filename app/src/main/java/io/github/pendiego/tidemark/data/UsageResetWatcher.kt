package io.github.pendiego.tidemark.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.pendiego.tidemark.WindowKind
import io.github.pendiego.tidemark.receiver.UsageRefreshReceiver

/** One usage window as last seen by the phone. */
internal data class UsageWindow(
    val key: String,
    val provider: String,
    val label: String,
    /** Epoch seconds; 0 = unknown. */
    val resetAt: Long,
    val percent: Int,
    val available: Boolean,
)

/**
 * Notifies when a usage window renews and keeps one alarm armed at the next renewal.
 *
 * The 5-minute refresh alarm is not allowed to run in Doze, so it can miss a renewal by an hour at
 * night; this alarm is allowed while idle and, with the exact-alarm permission, fires at the reset time.
 */
class UsageResetWatcher(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("usage_resets", Context.MODE_PRIVATE)
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    /** Without "Alarmes e lembretes" the renewal alarm is inexact: Android may deliver it up to an hour late. */
    fun canAlertOnTime(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        check()
    }

    /** Call after usage data changes and when the renewal alarm fires. */
    fun check(nowSeconds: Long = System.currentTimeMillis() / 1000) {
        val windows = accountUsages(appContext).flatMap { usage ->
            val account = usage.account
            WindowKind.entries.map { kind ->
                val window = usage.windows.firstOrNull { it.kind == kind }
                UsageWindow(
                    key = "${account.id}_${kind.key}",
                    provider = account.provider.title,
                    label = account.label,
                    resetAt = window?.resetAt ?: 0L,
                    percent = window?.percent ?: 0,
                    available = usage.hasUsage && window != null,
                )
            }
        }
        val tracked = windows.associate { it.key to (prefs.getLong(it.key + AT, 0L) to prefs.getInt(it.key + PERCENT, 0)) }
        val step = renewalStep(windows, tracked, nowSeconds)

        prefs.edit().apply {
            windows.forEach { remove(it.key + AT); remove(it.key + PERCENT) }
            step.tracked.forEach { (key, value) -> putLong(key + AT, value.first); putInt(key + PERCENT, value.second) }
        }.apply()

        val enabled = isEnabled()
        if (enabled) {
            step.renewed.forEach {
                UsageAlertNotifier(appContext).notifyRenewed(it)
                WearSyncRepository(appContext).publishRenewal(it, nowSeconds)
            }
        }
        val next = step.tracked.values.minOfOrNull { it.first }
        if (enabled && next != null) {
            // A little after the reset, so the refresh this alarm triggers already sees the new window.
            val at = next * 1000 + RESET_SLACK_MS
            if (canAlertOnTime()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent())
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pendingIntent())
            }
        } else {
            alarmManager.cancel(pendingIntent())
        }
    }

    // Same receiver as the periodic refresh, distinct request code so neither alarm replaces the other.
    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        appContext,
        1,
        Intent(appContext, UsageRefreshReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val AT = "_at"
        const val PERCENT = "_percent"
        const val RESET_SLACK_MS = 30_000L
    }
}

internal class RenewalStep(
    /** Windows that renewed since the last check, with the usage they had before renewing. */
    val renewed: List<UsageWindow>,
    /** Upcoming renewals to keep watching: key to (resetAt, percent). */
    val tracked: Map<String, Pair<Long, Int>>,
)

/**
 * A window renewed when the reset time recorded on an earlier check has passed. Comparing against the
 * recorded time (not the current data) still catches renewals that a refresh already overwrote.
 */
internal fun renewalStep(
    windows: List<UsageWindow>,
    tracked: Map<String, Pair<Long, Int>>,
    nowSeconds: Long,
): RenewalStep {
    val renewed = mutableListOf<UsageWindow>()
    val next = mutableMapOf<String, Pair<Long, Int>>()
    windows.forEach { window ->
        // A disconnected account is not watched; dropping it avoids a stale alert after reconnecting.
        if (!window.available) return@forEach
        val (trackedAt, trackedPercent) = tracked[window.key] ?: (0L to 0)
        // Nothing to announce for a window that was not being used.
        if (trackedAt in 1..nowSeconds && trackedPercent > 0) renewed += window.copy(percent = trackedPercent)
        if (window.resetAt > nowSeconds) next[window.key] = window.resetAt to window.percent
    }
    return RenewalStep(renewed, next)
}
