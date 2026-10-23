package io.github.pendiego.tidemark.data

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WearPreferenceListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        events.forEach { event ->
            val item = event.dataItem
            if (event.type == DataEvent.TYPE_CHANGED && item.uri.path == WearSyncRepository.PATH_USAGE_PREFERENCES) {
                val dataMap = DataMapItem.fromDataItem(item).dataMap
                val (tileShowsSevenDay, highUsageAlertsEnabled) = WearSyncRepository.preferencesFrom(dataMap)
                val settings = UsageSettings(this)
                settings.setTileShowsSevenDay(tileShowsSevenDay)
                settings.setHighUsageAlerts(highUsageAlertsEnabled)
                // The widget does not show preferences; only the watch needs the new values.
                WearSyncRepository(this).publishAccounts()
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (messageEvent.path == WearSyncRepository.PATH_REQUEST_USAGE_SNAPSHOT) {
            // Watch only asks when its data is missing or stale; refreshIfStale hits the network only if the cache expired.
            runCatching { UsageRefreshManager(this).refreshIfStale(force = false) }
            WearSyncRepository(this).publishAccounts(force = true)
            WearSyncRepository(this).publishLanguage(AppLanguage.current(this), force = true)
        }
    }
}
