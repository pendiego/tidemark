package io.github.pendiego.tidemark.wear

import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.WearableListenerService

class UsageDataListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        val store = WearSnapshotStore(this)
        var saved = false
        var languageChanged = false
        UsageComplicationService.updateIfChanged(this, store) {
            events.forEach { event ->
                if (event.type != DataEvent.TYPE_CHANGED) return@forEach
                val item = event.dataItem
                val path = item.uri.path.orEmpty()
                when {
                    path == WearSnapshotStore.PATH_ACCOUNTS -> store.save(DataMapItem.fromDataItem(item).dataMap)
                    path == WearLanguage.PATH_APP_LANGUAGE -> {
                        if (WearLanguage.apply(this, DataMapItem.fromDataItem(item).dataMap)) languageChanged = true
                        return@forEach
                    }
                    path.startsWith(WearRenewalNotifier.PATH_USAGE_RENEWED + "/") -> {
                        WearRenewalNotifier(this).show(path.substringAfterLast('/'), DataMapItem.fromDataItem(item).dataMap)
                        return@forEach
                    }
                    else -> return@forEach
                }
                saved = true
            }
        }
        if (languageChanged) WearLanguage.refreshSurfaces(this)
        // One Tile rebuild per batch; it also shows the stale hint, so heartbeats still count.
        if (saved) TileService.getUpdater(this).requestUpdate(UsageTileService::class.java)
    }
}
