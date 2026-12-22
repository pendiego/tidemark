package io.github.pendiego.tidemark.wear

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ColorRamp
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import java.time.Instant

/** What one watch-face slot shows for a provider; null percents mean "no data yet". */
internal data class ComplicationUsage(
    val name: String,
    val icon: Int,
    val fiveHourPercent: Int?,
    val sevenDayPercent: Int?,
    /** Epoch seconds; 0 = unknown. */
    val fiveHourResetAt: Long,
)

internal fun claudeComplicationUsage(store: WearSnapshotStore): ComplicationUsage =
    providerComplicationUsage(store.active("claude"), "Claude", R.drawable.ic_brand_claude)

internal fun codexComplicationUsage(store: WearSnapshotStore): ComplicationUsage =
    providerComplicationUsage(store.active("codex"), "Codex", R.drawable.ic_brand_codex)

private fun providerComplicationUsage(account: WearAccount?, name: String, icon: Int): ComplicationUsage {
    val has = account?.hasUsage == true
    val fiveHour = account?.windows?.firstOrNull { it.kind == "5h" }
    val sevenDay = account?.windows?.firstOrNull { it.kind == "7d" }
    return ComplicationUsage(
        name = name,
        icon = icon,
        fiveHourPercent = fiveHour?.percent?.takeIf { has },
        sevenDayPercent = sevenDay?.percent?.takeIf { has },
        fiveHourResetAt = if (has) fiveHour?.resetAt ?: 0L else 0L,
    )
}

/** Claude usage on the watch face (like the built-in stress/sleep slots). */
class ClaudeComplicationService : UsageComplicationService() {
    override fun usage(): ComplicationUsage = claudeComplicationUsage(WearSnapshotStore(this))
}

/** Codex usage on the watch face. */
class CodexComplicationService : UsageComplicationService() {
    override fun usage(): ComplicationUsage = codexComplicationUsage(WearSnapshotStore(this))
}

abstract class UsageComplicationService : SuspendingComplicationDataSourceService() {
    internal abstract fun usage(): ComplicationUsage

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? =
        build(request.complicationType, usage(), tapAction())

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val u = usage()
        val previewReset = System.currentTimeMillis() / 1000 + 2 * 3600 + 18 * 60
        return build(type, u.copy(fiveHourPercent = 36, sevenDayPercent = 68, fiveHourResetAt = previewReset), tap = null)
    }

    private fun tapAction(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, WearMainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun build(type: ComplicationType, u: ComplicationUsage, tap: PendingIntent?): ComplicationData? {
        val percent = u.fiveHourPercent
        // The brand mark names the provider, so the short slots spend their few characters on numbers.
        // Faces draw the mark as-is: only Claude's mark is light; dark marks need light ink on a black face.
        val mark = Icon.createWithResource(this, u.icon).apply { if (u.icon != R.drawable.ic_brand_claude) setTint(SURFACE) }
        val icon = MonochromaticImage.Builder(mark).build()
        val percentText = text(percent?.let { "$it%" } ?: "--")
        val description = text(
            if (percent == null) {
                getString(R.string.complication_set_up, u.name)
            } else {
                getString(R.string.complication_description, u.name, percent, u.sevenDayPercent)
            },
        )
        // Live countdown rendered by the watch face itself: no wake-ups or resyncs to keep it current.
        fun countdown(template: String): ComplicationText? = u.fiveHourResetAt.takeIf { it > 0L && percent != null }?.let {
            TimeDifferenceComplicationText.Builder(
                TimeDifferenceStyle.SHORT_DUAL_UNIT,
                CountDownTimeReference(Instant.ofEpochSecond(it)),
            ).setText(template).build()
        }
        val shortTitle = countdown("^1") ?: text(if (percent == null) u.name else "5h")
        return when (type) {
            ComplicationType.RANGED_VALUE -> RangedValueComplicationData.Builder(
                value = (percent ?: 0).coerceIn(0, 100).toFloat(),
                min = 0f,
                max = 100f,
                contentDescription = description,
            )
                // Edge slots (Samsung faces) print the title instead of the text and fit ~4 characters:
                // leave the title out so the percent shows; the arc and icon carry the rest.
                .setText(percentText)
                .setMonochromaticImage(icon)
                // Honoured only by faces that read ColorRamp; Samsung's Circle Info Board keeps its own grey.
                .setColorRamp(ColorRamp(intArrayOf(ACCENT, ACCENT), interpolated = false))
                .setTapAction(tap)
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(percentText, description)
                .setTitle(shortTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tap)
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text(
                    if (percent == null) {
                        getString(R.string.complication_set_up, u.name)
                    } else {
                        "${u.name} · 5h $percent% · 7d ${u.sevenDayPercent}%"
                    },
                ),
                description,
            )
                .setTitle(countdown(getString(R.string.complication_renews_in)))
                .setMonochromaticImage(icon)
                .setTapAction(tap)
                .build()
            else -> null
        }
    }

    private fun text(value: String) = PlainComplicationText.Builder(value).build()

    companion object {
        private const val ACCENT = 0xFFC96442.toInt()
        private const val SURFACE = 0xFFFAF9F5.toInt()

        /**
         * Runs [save] and pushes only the watch-face slots whose shown values changed: heartbeats that
         * only move `updatedAt` cost no complication binds.
         */
        fun updateIfChanged(context: Context, store: WearSnapshotStore, save: () -> Unit) {
            val claude = claudeComplicationUsage(store)
            val codex = codexComplicationUsage(store)
            save()
            if (claudeComplicationUsage(store) != claude) request(context, ClaudeComplicationService::class.java)
            if (codexComplicationUsage(store) != codex) request(context, CodexComplicationService::class.java)
        }

        /** Rebuilds both slots: their text is resolved in the app language at request time. */
        fun requestAll(context: Context) {
            request(context, ClaudeComplicationService::class.java)
            request(context, CodexComplicationService::class.java)
        }

        private fun request(context: Context, service: Class<out UsageComplicationService>) =
            ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, service)).requestUpdateAll()
    }
}
