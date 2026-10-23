package io.github.pendiego.tidemark.data

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList

/** Per-app language via the platform (API 33+, "" follows the system). */
object AppLanguage {
    const val SYSTEM = ""
    const val PORTUGUESE = "pt-BR"
    const val ENGLISH = "en"

    fun isSelectable(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** One of SYSTEM / PORTUGUESE / ENGLISH. */
    fun current(context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return SYSTEM
        val manager = context.getSystemService(LocaleManager::class.java) ?: return SYSTEM
        return normalize(manager.applicationLocales.toLanguageTags())
    }

    fun set(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        manager.applicationLocales =
            if (tag == SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    }

    /** Maps any tag list (e.g. "en-US,pt-BR" set from system Settings) to a supported choice; first entry wins. */
    internal fun normalize(tags: String): String {
        val first = tags.substringBefore(',').trim().lowercase()
        return when {
            first.startsWith("en") -> ENGLISH
            first.startsWith("pt") -> PORTUGUESE
            else -> SYSTEM
        }
    }
}
