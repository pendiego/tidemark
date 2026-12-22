package io.github.pendiego.tidemark.data

import android.content.Context
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.pendiego.tidemark.WindowKind
import org.json.JSONArray
import org.json.JSONObject

class WearSyncRepository(context: Context) {
    private val appContext = context.applicationContext
    private val syncState = appContext.getSharedPreferences("wear_sync_state", Context.MODE_PRIVATE)

    /** Sends the language chosen on the phone; deduped by signature, forced when the watch asks. */
    fun publishLanguage(tag: String, force: Boolean = false) =
        send(PATH_APP_LANGUAGE, statePrefix = "language_", signature = tag, refreshedAt = 0L, force) {
            putString(KEY_LANGUAGE_TAG, tag)
        }

    /** Sends every account (Claude first) plus the shared preferences; forced when the watch asks. */
    fun publishAccounts(force: Boolean = false) {
        val usages = accountUsages(appContext)
        val settings = UsageSettings(appContext)
        // Everything the watch renders except updated_at, so freshness alone only rides the heartbeat.
        val signature = usages.joinToString(";") { u ->
            listOf(
                u.account.id, u.account.provider.id, u.account.label, u.active, u.slotted, u.signedIn, u.hasUsage,
                u.windows.joinToString(",") { "${it.kind.key}:${it.percent}:${it.resetAt}" },
            ).joinToString("|")
        } + "#${settings.tileShowsSevenDay}|${settings.highUsageAlertsEnabled}"
        val json = JSONArray(
            usages.map { u ->
                fun percent(kind: WindowKind) = u.windows.firstOrNull { it.kind == kind }?.percent ?: 0
                fun resetAt(kind: WindowKind) = u.windows.firstOrNull { it.kind == kind }?.resetAt ?: 0L
                JSONObject()
                    .put("id", u.account.id)
                    .put("provider", u.account.provider.id)
                    .put("label", u.account.label)
                    .put("active", u.active)
                    .put("slotted", u.slotted)
                    .put("signed_in", u.signedIn)
                    .put("has_usage", u.hasUsage)
                    .put("five_hour_percent", percent(WindowKind.FiveHour))
                    .put("seven_day_percent", percent(WindowKind.SevenDay))
                    .put("five_hour_reset_at", resetAt(WindowKind.FiveHour))
                    .put("seven_day_reset_at", resetAt(WindowKind.SevenDay))
                    .put(
                        "windows",
                        JSONArray(
                            u.windows.map { w ->
                                JSONObject()
                                    .put("kind", w.kind.key)
                                    .put("percent", w.percent)
                                    .put("reset_at", w.resetAt)
                            },
                        ),
                    )
                    .put("updated_at", u.refreshedAt)
            },
        ).toString()
        send(PATH_ACCOUNTS, statePrefix = "accounts_", signature, usages.maxOfOrNull { it.refreshedAt } ?: 0L, force) {
            putString(KEY_ACCOUNTS, json)
            putBoolean(KEY_TILE_SHOWS_SEVEN_DAY, settings.tileShowsSevenDay)
            putBoolean(KEY_HIGH_USAGE_ALERTS, settings.highUsageAlertsEnabled)
        }
    }

    /**
     * Sends a DataItem only when something the watch shows changed (urgent), or as a non-urgent
     * heartbeat so the watch can tell fresh data from stale. `force` is for explicit watch
     * requests, e.g. a freshly installed watch app that has no data yet.
     */
    private fun send(
        path: String,
        statePrefix: String,
        signature: String,
        refreshedAt: Long,
        force: Boolean,
        fill: DataMap.(now: Long) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        val signatureKey = statePrefix + STATE_SIGNATURE
        val refreshedKey = statePrefix + STATE_REFRESHED_AT
        val publishedKey = statePrefix + STATE_PUBLISHED_AT
        val changed = signature != syncState.getString(signatureKey, null)
        val heartbeatDue = refreshedAt != syncState.getLong(refreshedKey, 0L) &&
            now - syncState.getLong(publishedKey, 0L) >= HEARTBEAT_MS
        if (!force && !changed && !heartbeatDue) return

        val request = PutDataMapRequest.create(path).apply {
            dataMap.fill(now)
            // Identical DataItems are not redelivered; a forced send must differ.
            if (force) dataMap.putLong(KEY_FORCED_AT, now)
        }.asPutDataRequest().apply {
            if (changed || force) setUrgent()
        }

        runCatching {
            Wearable.getDataClient(appContext).putDataItem(request).addOnSuccessListener {
                syncState.edit()
                    .putString(signatureKey, signature)
                    .putLong(refreshedKey, refreshedAt)
                    .putLong(publishedKey, now)
                    .apply()
            }
        }
    }

    /**
     * Asks the watch app to show a renewal notification itself. Galaxy Wearable's phone-notification
     * mirroring is optional and was off in testing, so the alert travels on our own Data Layer path.
     * Urgent and unique per event; a watch that was out of range gets it on reconnect and drops it if old.
     */
    internal fun publishRenewal(window: UsageWindow, renewedAt: Long) {
        val request = PutDataMapRequest.create("$PATH_USAGE_RENEWED/${window.key}").apply {
            dataMap.putString(KEY_RENEWAL_PROVIDER, window.provider)
            dataMap.putString(KEY_RENEWAL_LABEL, window.label)
            dataMap.putInt(KEY_RENEWAL_PERCENT, window.percent)
            dataMap.putLong(KEY_RENEWAL_AT, renewedAt)
        }.asPutDataRequest().setUrgent()
        runCatching { Wearable.getDataClient(appContext).putDataItem(request) }
    }

    companion object {
        const val PATH_ACCOUNTS = "/accounts"
        const val KEY_ACCOUNTS = "accounts"
        const val PATH_USAGE_PREFERENCES = "/usage_preferences"
        const val PATH_REQUEST_USAGE_SNAPSHOT = "/request_usage_snapshot"
        const val PATH_APP_LANGUAGE = "/app_language"
        const val KEY_LANGUAGE_TAG = "language_tag"
        const val PATH_USAGE_RENEWED = "/usage_renewed"
        const val KEY_RENEWAL_PROVIDER = "provider"
        const val KEY_RENEWAL_LABEL = "label"
        const val KEY_RENEWAL_PERCENT = "percent"
        const val KEY_RENEWAL_AT = "renewed_at"
        const val KEY_TILE_SHOWS_SEVEN_DAY = "tile_shows_seven_day"
        const val KEY_HIGH_USAGE_ALERTS = "high_usage_alerts"
        const val KEY_FORCED_AT = "forced_at"
        private const val HEARTBEAT_MS = 15 * 60_000L
        private const val STATE_SIGNATURE = "signature"
        private const val STATE_REFRESHED_AT = "refreshed_at"
        private const val STATE_PUBLISHED_AT = "published_at"

        fun preferencesFrom(dataMap: DataMap): Pair<Boolean, Boolean> {
            return dataMap.getBoolean(KEY_TILE_SHOWS_SEVEN_DAY, true) to
                dataMap.getBoolean(KEY_HIGH_USAGE_ALERTS, false)
        }
    }
}
