package io.github.pendiego.tidemark.wear

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.google.android.gms.wearable.DataMap
import org.json.JSONArray
import org.json.JSONObject

/** One usage window as sent over `/accounts`. */
data class WearWindow(val kind: String, val percent: Int, val resetAt: Long)

/** The phone's view of one account, as sent over `/accounts`. */
data class WearAccount(
    val id: String,
    val provider: String,
    val label: String,
    val active: Boolean,
    val slotted: Boolean,
    val signedIn: Boolean,
    val hasUsage: Boolean,
    val windows: List<WearWindow>,
    val updatedAt: Long,
) {
    fun isStale(nowMs: Long): Boolean = !hasUsage || nowMs - updatedAt > STALE_AFTER_MS
}

data class WearPreferences(val tileShowsSevenDay: Boolean, val highUsageAlertsEnabled: Boolean)

const val STALE_AFTER_MS = 45 * 60_000L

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

internal fun brandRes(provider: String): Int = when (provider) {
    "codex" -> R.drawable.ic_brand_codex
    "opencode" -> R.drawable.ic_brand_opencode
    "copilot" -> R.drawable.ic_brand_copilot
    else -> R.drawable.ic_brand_claude
}

@StringRes
internal fun windowLabel(kind: String): Int = when (kind) {
    "7d" -> R.string.window_7d
    "month" -> R.string.window_month
    else -> R.string.window_5h
}

class WearSnapshotStore(context: Context) {
    private val prefs = context.getSharedPreferences("wear_snapshot", Context.MODE_PRIVATE)

    fun preferences(): WearPreferences = WearPreferences(
        tileShowsSevenDay = prefs.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true),
        highUsageAlertsEnabled = prefs.getBoolean(KEY_HIGH_USAGE_ALERTS, false),
    )

    fun slots(): List<WearAccount> = readAccounts().filter { it.slotted }.take(2)

    fun active(provider: String): WearAccount? =
        readAccounts().firstOrNull { it.active && it.provider == provider }

    fun readAccounts(): List<WearAccount> {
        val json = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val o = array.getJSONObject(index)
                val windows = readWindows(o)
                WearAccount(
                    id = o.optString("id"),
                    provider = o.optString("provider"),
                    label = o.optString("label"),
                    active = o.optBoolean("active", false),
                    slotted = o.optBoolean("slotted", false),
                    signedIn = o.optBoolean("signed_in", false),
                    hasUsage = o.optBoolean("has_usage", false) && windows.isNotEmpty(),
                    windows = windows,
                    updatedAt = o.optLong("updated_at", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readWindows(o: JSONObject): List<WearWindow> {
        val array = o.optJSONArray("windows") ?: return emptyList()
        return List(array.length()) { index ->
            val w = array.optJSONObject(index)
            if (w == null) null else WearWindow(
                kind = w.optString("kind"),
                percent = w.optInt("percent", 0),
                resetAt = w.optLong("reset_at", 0L),
            )
        }.filterNotNull()
    }

    fun save(dataMap: DataMap) {
        prefs.edit()
            .putString(KEY_ACCOUNTS, dataMap.getString(KEY_ACCOUNTS) ?: "[]")
            .putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, dataMap.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true))
            .putBoolean(KEY_HIGH_USAGE_ALERTS, dataMap.getBoolean(KEY_HIGH_USAGE_ALERTS, false))
            .apply()
    }

    fun updatePreferences(tileShowsSevenDay: Boolean, highUsageAlertsEnabled: Boolean): WearPreferences {
        prefs.edit()
            .putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, tileShowsSevenDay)
            .putBoolean(KEY_HIGH_USAGE_ALERTS, highUsageAlertsEnabled)
            .apply()
        return preferences()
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
        const val KEY_TILE_SHOWS_SEVEN_DAY = "tile_shows_seven_day"
        const val KEY_HIGH_USAGE_ALERTS = "high_usage_alerts"
        /** Still written by WearPreferenceSync for the phone's preferences path. */
        const val KEY_UPDATED_AT = "updated_at"
    }
}
