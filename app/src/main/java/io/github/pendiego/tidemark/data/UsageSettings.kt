package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences

/** App-wide watch/alert preferences, shared by every account. */
class UsageSettings(context: Context) {
    // Pre-multi-account file name and keys: upgrades keep the user's choices.
    private val prefs = context.applicationContext.getSharedPreferences("usage_snapshot", Context.MODE_PRIVATE)

    val tileShowsSevenDay: Boolean get() = prefs.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true)

    val highUsageAlertsEnabled: Boolean get() = prefs.getBoolean(KEY_HIGH_USAGE_ALERTS, false)

    val paceAlertsEnabled: Boolean get() = prefs.getBoolean(KEY_PACE_ALERTS, false)

    fun setTileShowsSevenDay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, enabled).apply()
    }

    fun setHighUsageAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_USAGE_ALERTS, enabled).apply()
    }

    fun setPaceAlerts(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PACE_ALERTS, enabled).apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    private companion object {
        const val KEY_TILE_SHOWS_SEVEN_DAY = "tile_shows_seven_day"
        const val KEY_HIGH_USAGE_ALERTS = "high_usage_alerts"
        const val KEY_PACE_ALERTS = "pace_alerts"
    }
}
