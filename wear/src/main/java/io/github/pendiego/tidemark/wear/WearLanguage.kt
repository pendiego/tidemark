package io.github.pendiego.tidemark.wear

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.wear.tiles.TileService
import com.google.android.gms.wearable.DataMap

/** Applies the language chosen on the phone (path [PATH_APP_LANGUAGE]); "" follows the watch's system language. */
object WearLanguage {
    const val PATH_APP_LANGUAGE = "/app_language"
    const val KEY_LANGUAGE_TAG = "language_tag"

    /** True when the app language actually changed. */
    fun apply(context: Context, dataMap: DataMap): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val manager = context.getSystemService(LocaleManager::class.java) ?: return false
        val tag = dataMap.getString(KEY_LANGUAGE_TAG).orEmpty()
        if (manager.applicationLocales.toLanguageTags() == tag) return false
        manager.applicationLocales =
            if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        return true
    }

    /** Tile and complication text is built at request time, so rebuild both after a language change. */
    fun refreshSurfaces(context: Context) {
        TileService.getUpdater(context).requestUpdate(UsageTileService::class.java)
        UsageComplicationService.requestAll(context)
    }
}
