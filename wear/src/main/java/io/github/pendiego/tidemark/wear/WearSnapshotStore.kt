package io.github.pendiego.tidemark.wear

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.wearable.DataMap
import org.json.JSONArray

/** The phone's view of one account, as sent over `/accounts`. */
data class WearAccount(
    val id: String,
    val provider: String,
    val label: String,
    val active: Boolean,
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    val fiveHourResetAt: Long,
    val sevenDayResetAt: Long,
    val updatedAt: Long,
) {
    val isCodex: Boolean get() = provider == WearSnapshotStore.PROVIDER_CODEX

    fun isStale(nowMs: Long): Boolean = !hasUsage || nowMs - updatedAt > STALE_AFTER_MS
}

/** The active Claude account; Tile, complication and settings read only this. */
data class WearSnapshot(
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    val hasUsage: Boolean,
    val tileShowsSevenDay: Boolean,
    val highUsageAlertsEnabled: Boolean,
    /** When the phone last fetched this usage (epoch ms). */
    val updatedAt: Long,
    val fiveHourResetAt: Long = 0L,
    val sevenDayResetAt: Long = 0L,
) {
    fun fiveHourReset(nowMs: Long): String = countdownLabel(fiveHourResetAt, "--", nowMs)

    fun sevenDayReset(nowMs: Long): String = countdownLabel(sevenDayResetAt, "--", nowMs)

    fun isStale(nowMs: Long): Boolean = !hasUsage || nowMs - updatedAt > STALE_AFTER_MS
}

// Matches the phone's 15 min heartbeat plus slack for a deferred background refresh.
const val STALE_AFTER_MS = 20 * 60_000L

/** Sentinel for a countdown whose window is due to reset; mapped to a string resource where shown. */
const val RESET_AWAITING = "awaiting"

/** Countdown to an epoch-seconds reset; falls back to [fallback] when unknown. */
fun countdownLabel(resetAtSeconds: Long, fallback: String, nowMs: Long): String {
    if (resetAtSeconds <= 0L) return fallback
    val seconds = resetAtSeconds - nowMs / 1000
    if (seconds <= 0) return RESET_AWAITING
    val days = seconds / 86_400
    val hours = seconds % 86_400 / 3_600
    val minutes = seconds % 3_600 / 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}min"
        else -> "${maxOf(minutes, 1)}min"
    }
}

/** The active Codex account; the Codex Tile/complication read only this. */
data class CodexWear(
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val fiveHourPercent: Int,
    val sevenDayPercent: Int,
    val fiveHourResetAt: Long,
    val sevenDayResetAt: Long,
    val updatedAt: Long,
) {
    fun isStale(nowMs: Long): Boolean = !hasUsage || nowMs - updatedAt > STALE_AFTER_MS
}

class WearSnapshotStore(context: Context) {
    private val prefs = context.getSharedPreferences("wear_snapshot", Context.MODE_PRIVATE)

    fun read(): WearSnapshot {
        val active = readAccounts().firstOrNull { it.active && !it.isCodex }
        return WearSnapshot(
            fiveHourPercent = active?.fiveHourPercent ?: 0,
            sevenDayPercent = active?.sevenDayPercent ?: 0,
            hasUsage = active?.hasUsage == true,
            tileShowsSevenDay = prefs.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true),
            highUsageAlertsEnabled = prefs.getBoolean(KEY_HIGH_USAGE_ALERTS, false),
            updatedAt = active?.updatedAt ?: 0L,
            fiveHourResetAt = active?.fiveHourResetAt ?: 0L,
            sevenDayResetAt = active?.sevenDayResetAt ?: 0L,
        )
    }

    fun readCodex(): CodexWear {
        val active = readAccounts().firstOrNull { it.active && it.isCodex }
        return CodexWear(
            signedIn = active?.signedIn == true,
            hasUsage = active?.hasUsage == true,
            fiveHourPercent = active?.fiveHourPercent ?: 0,
            sevenDayPercent = active?.sevenDayPercent ?: 0,
            fiveHourResetAt = active?.fiveHourResetAt ?: 0L,
            sevenDayResetAt = active?.sevenDayResetAt ?: 0L,
            updatedAt = active?.updatedAt ?: 0L,
        )
    }

    fun readAccounts(): List<WearAccount> {
        val json = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val o = array.getJSONObject(index)
                WearAccount(
                    id = o.optString("id"),
                    provider = o.optString("provider"),
                    label = o.optString("label"),
                    active = o.optBoolean("active", false),
                    signedIn = o.optBoolean("signed_in", false),
                    hasUsage = o.optBoolean("has_usage", false),
                    fiveHourPercent = o.optInt("five_hour_percent", 0),
                    sevenDayPercent = o.optInt("seven_day_percent", 0),
                    fiveHourResetAt = o.optLong("five_hour_reset_at", 0L),
                    sevenDayResetAt = o.optLong("seven_day_reset_at", 0L),
                    updatedAt = o.optLong("updated_at", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun save(dataMap: DataMap) {
        prefs.edit()
            .putString(KEY_ACCOUNTS, dataMap.getString(KEY_ACCOUNTS) ?: "[]")
            .putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, dataMap.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true))
            .putBoolean(KEY_HIGH_USAGE_ALERTS, dataMap.getBoolean(KEY_HIGH_USAGE_ALERTS, false))
            .apply()
    }

    fun updatePreferences(tileShowsSevenDay: Boolean, highUsageAlertsEnabled: Boolean): WearSnapshot {
        prefs.edit()
            .putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, tileShowsSevenDay)
            .putBoolean(KEY_HIGH_USAGE_ALERTS, highUsageAlertsEnabled)
            .apply()
        return read()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PATH_ACCOUNTS = "/accounts"
        const val KEY_ACCOUNTS = "accounts"
        const val PROVIDER_CODEX = "codex"
        const val KEY_TILE_SHOWS_SEVEN_DAY = "tile_shows_seven_day"
        const val KEY_HIGH_USAGE_ALERTS = "high_usage_alerts"
        /** Still written by WearPreferenceSync for the phone's preferences path. */
        const val KEY_UPDATED_AT = "updated_at"
    }
}
