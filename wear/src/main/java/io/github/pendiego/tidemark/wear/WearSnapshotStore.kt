package io.github.pendiego.tidemark.wear

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.google.android.gms.wearable.DataMap
import org.json.JSONArray
import org.json.JSONObject
import io.github.pendiego.tidemark.brand.R as BrandR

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

const val HIGH_USAGE_PERCENT = 90

const val MAX_SLOTS = 4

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

internal fun Context.windowCaption(window: WearWindow, stale: Boolean, nowMs: Long): String {
    if (stale) return getString(R.string.wear_stale)
    val label = getString(windowLabel(window.kind))
    if (window.resetAt <= 0L) return label
    val countdown = countdownLabel(window.resetAt, "--", nowMs)
    return if (countdown == RESET_AWAITING) getString(R.string.renewal_awaiting) else "$label · $countdown"
}

internal fun List<WearAccount>.slots(): List<WearAccount> = filter { it.slotted && it.hasUsage }.take(MAX_SLOTS)

internal fun List<WearWindow>.headlineOrNull(): WearWindow? = takeIf { it.isNotEmpty() }?.headline()

internal fun List<WearWindow>.headline(): WearWindow =
    filter { it.percent >= HIGH_USAGE_PERCENT }.maxByOrNull { it.percent } ?: first()

@ColorRes
internal fun windowColorRes(kind: String, percent: Int): Int = when {
    percent >= HIGH_USAGE_PERCENT -> BrandR.color.dark_danger_ink
    kind == "5h" -> BrandR.color.dark_accent
    else -> BrandR.color.dark_ink2
}

internal fun Context.windowShortLabel(kind: String): String = when (kind) {
    "5h" -> "5h"
    "7d" -> "7d"
    else -> getString(R.string.window_month)
}

internal fun Context.usageDescription(name: String, windows: List<WearWindow>): String =
    "$name: " + windows.joinToString(", ") { usageDescription(windowShortLabel(it.kind), it.percent) }

internal fun Context.usageDescription(window: String, percent: Int): String =
    getString(R.string.window_percent, window, percent)

internal fun brandRes(provider: String): Int = when (provider) {
    "codex" -> BrandR.drawable.ic_brand_codex
    "opencode" -> BrandR.drawable.ic_brand_opencode
    "copilot" -> BrandR.drawable.ic_brand_copilot
    else -> BrandR.drawable.ic_brand_claude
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

    fun highlights(): Map<String, String> = prefs.all.entries
        .filter { it.key.startsWith(KEY_HIGHLIGHT) }
        .associate { it.key.removePrefix(KEY_HIGHLIGHT) to it.value.toString() }

    fun saveHighlight(accountId: String, kind: String) {
        prefs.edit().putString(KEY_HIGHLIGHT + accountId, kind).apply()
    }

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
        private const val KEY_HIGHLIGHT = "highlight_"
        /** Still written by WearPreferenceSync for the phone's preferences path. */
        const val KEY_UPDATED_AT = "updated_at"
    }
}
