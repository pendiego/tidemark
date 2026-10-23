package io.github.pendiego.tidemark.data

import android.content.Context
import android.content.SharedPreferences

/** Latest Claude usage of one account. */
class UsageRepository(context: Context, accountId: String) {
    private val prefs = context.applicationContext.getSharedPreferences("usage_snapshot_$accountId", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun currentSnapshot(): UsageSnapshot = UsageSnapshot(
        fiveHourPercent = prefs.getInt(KEY_FIVE_HOUR_PERCENT, 0),
        sevenDayPercent = prefs.getInt(KEY_SEVEN_DAY_PERCENT, 0),
        hasUsage = prefs.getBoolean(KEY_HAS_USAGE, false),
        fiveHourResetAt = prefs.getLong(KEY_FIVE_HOUR_RESET_AT, 0L),
        sevenDayResetAt = prefs.getLong(KEY_SEVEN_DAY_RESET_AT, 0L),
        error = prefs.getString(KEY_ERROR, null).orEmpty(),
    )

    fun save(snapshot: UsageSnapshot) {
        prefs.edit()
            .putInt(KEY_FIVE_HOUR_PERCENT, snapshot.fiveHourPercent)
            .putInt(KEY_SEVEN_DAY_PERCENT, snapshot.sevenDayPercent)
            .putBoolean(KEY_HAS_USAGE, snapshot.hasUsage)
            .putLong(KEY_FIVE_HOUR_RESET_AT, snapshot.fiveHourResetAt)
            .putLong(KEY_SEVEN_DAY_RESET_AT, snapshot.sevenDayResetAt)
            .putString(KEY_ERROR, snapshot.error)
            .apply()
    }

    fun lastRefreshAt(): Long = prefs.getLong(KEY_LAST_REFRESH_AT, 0L)

    fun markRefreshedAt(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_REFRESH_AT, timestamp).apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val KEY_FIVE_HOUR_PERCENT = "five_hour_percent"
        const val KEY_SEVEN_DAY_PERCENT = "seven_day_percent"
        const val KEY_HAS_USAGE = "has_usage"
        const val KEY_FIVE_HOUR_RESET_AT = "five_hour_reset_at"
        const val KEY_SEVEN_DAY_RESET_AT = "seven_day_reset_at"
        const val KEY_ERROR = "error"
        const val KEY_LAST_REFRESH_AT = "last_refresh_at"
    }
}
