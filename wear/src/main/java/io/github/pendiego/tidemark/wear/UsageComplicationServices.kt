package io.github.pendiego.tidemark.wear

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import androidx.wear.watchface.complications.data.ColorRamp
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountDownTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import java.time.Instant
import io.github.pendiego.tidemark.brand.R as BrandR

internal data class ComplicationUsage(
    val accountId: String?,
    val name: String,
    val icon: Int,
    val main: WearWindow?,
    val other: WearWindow?,
)

internal fun providerComplicationUsage(account: WearAccount?, name: String, icon: Int): ComplicationUsage {
    val windows = account?.takeIf { it.hasUsage }?.windows.orEmpty()
    val main = windows.headlineOrNull()
    val other = if (main == null) null else windows.filter { it !== main }.maxByOrNull { it.percent }
    return ComplicationUsage(account?.id, name, icon, main, other)
}

internal fun closestComplicationUsage(accounts: List<WearAccount>): ComplicationUsage {
    val best = accounts.slots()
        .flatMap { account -> account.windows.map { account to it } }
        .maxByOrNull { it.second.percent }
        ?: return ComplicationUsage(null, "Tidemark", R.drawable.ic_closest, null, null)
    val (account, main) = best
    val other = account.windows.filter { it !== main }.maxByOrNull { it.percent }
    return ComplicationUsage(account.id, account.label, brandRes(account.provider), main, other)
}

private fun List<WearWindow>.headlineOrNull(): WearWindow? = takeIf { it.isNotEmpty() }?.headline()

/** Claude usage on the watch face (like the built-in stress/sleep slots). */
class ClaudeComplicationService : UsageComplicationService()

/** Codex usage on the watch face. */
class CodexComplicationService : UsageComplicationService()

class OpenCodeComplicationService : UsageComplicationService()

class CopilotComplicationService : UsageComplicationService()

class ClosestComplicationService : UsageComplicationService()

private val USAGES: Map<Class<out UsageComplicationService>, (WearSnapshotStore) -> ComplicationUsage> = mapOf(
    ClaudeComplicationService::class.java to { store ->
        providerComplicationUsage(store.active("claude"), "Claude", BrandR.drawable.ic_brand_claude)
    },
    CodexComplicationService::class.java to { store ->
        providerComplicationUsage(store.active("codex"), "Codex", BrandR.drawable.ic_brand_codex)
    },
    OpenCodeComplicationService::class.java to { store ->
        providerComplicationUsage(store.active("opencode"), "OpenCode Go", BrandR.drawable.ic_brand_opencode)
    },
    CopilotComplicationService::class.java to { store ->
        providerComplicationUsage(store.active("copilot"), "Copilot", BrandR.drawable.ic_brand_copilot)
    },
    ClosestComplicationService::class.java to { store -> closestComplicationUsage(store.readAccounts()) },
)

abstract class UsageComplicationService : SuspendingComplicationDataSourceService() {
    internal fun usage(): ComplicationUsage = USAGES.getValue(this::class.java)(WearSnapshotStore(this))

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val u = usage()
        return build(request.complicationType, u, tapAction(u.accountId))
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val reset = System.currentTimeMillis() / 1000
        val twoHours = reset + 2 * 3600 + 18 * 60
        val elevenDays = reset + 11 * 86_400L
        val preview = when (this) {
            is OpenCodeComplicationService -> usage().copy(
                accountId = null,
                main = WearWindow("5h", 36, twoHours),
                other = WearWindow("month", 68, elevenDays),
            )
            is CopilotComplicationService -> usage().copy(
                accountId = null,
                main = WearWindow("month", 36, elevenDays),
                other = null,
            )
            is ClosestComplicationService -> usage().copy(
                accountId = null,
                name = "Claude",
                icon = BrandR.drawable.ic_brand_claude,
                main = WearWindow("5h", 36, twoHours),
                other = WearWindow("7d", 68, reset + 3 * 86_400L),
            )
            else -> usage().copy(
                accountId = null,
                main = WearWindow("5h", 36, twoHours),
                other = WearWindow("7d", 68, reset + 3 * 86_400L),
            )
        }
        return build(type, preview, tap = null)
    }

    private fun tapAction(accountId: String?): PendingIntent =
        WearMainActivity.openIntent(this, accountId)

    internal fun build(type: ComplicationType, u: ComplicationUsage, tap: PendingIntent?): ComplicationData? {
        val main = u.main
        val percent = main?.percent
        val surface = getColor(BrandR.color.dark_ink)
        // The brand mark names the provider, so the short slots spend their few characters on numbers.
        val mark = Icon.createWithResource(this, u.icon).apply { if (u.icon != BrandR.drawable.ic_brand_claude) setTint(surface) }
        val icon = MonochromaticImage.Builder(mark).build()
        val percentText = text(percent?.let { "$it%" } ?: "--")
        val setUp = getString(R.string.complication_set_up, u.name)
        val description = text(
            if (main == null) setUp else usageDescription(u.name, listOfNotNull(main, u.other)),
        )
        // Live countdown rendered by the watch face itself: no wake-ups or resyncs to keep it current.
        fun countdown(template: String): ComplicationText? = main?.resetAt?.takeIf { it > 0L && percent != null }?.let {
            TimeDifferenceComplicationText.Builder(
                TimeDifferenceStyle.SHORT_DUAL_UNIT,
                CountDownTimeReference(Instant.ofEpochSecond(it)),
            ).setText(template).build()
        }
        val shortTitle = countdown("^1") ?: text(if (main == null) u.name else windowShortLabel(main.kind))
        val ramp = getColor(if (main == null) BrandR.color.dark_accent else windowColorRes(main.kind, main.percent))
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
                .setColorRamp(ColorRamp(intArrayOf(ramp, ramp), interpolated = false))
                .setTapAction(tap)
                .build()
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(percentText, description)
                .setTitle(shortTitle)
                .setMonochromaticImage(icon)
                .setTapAction(tap)
                .build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                text(
                    if (main == null) {
                        setUp
                    } else buildString {
                        append(u.name).append(" · ")
                        append(windowShortLabel(main.kind)).append(' ').append(main.percent).append('%')
                        u.other?.let {
                            append(" · ").append(windowShortLabel(it.kind)).append(' ').append(it.percent).append('%')
                        }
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
        /**
         * Runs [save] and pushes only the watch-face slots whose shown values changed: heartbeats that
         * only move `updatedAt` cost no complication binds.
         */
        fun updateIfChanged(context: Context, store: WearSnapshotStore, save: () -> Unit) {
            val before = USAGES.mapValues { it.value(store) }
            save()
            USAGES.forEach { (service, read) ->
                if (read(store) != before.getValue(service)) request(context, service)
            }
        }

        fun requestAll(context: Context) = USAGES.keys.forEach { request(context, it) }

        private fun request(context: Context, service: Class<out UsageComplicationService>) =
            ComplicationDataSourceUpdateRequester.create(context, ComponentName(context, service)).requestUpdateAll()
    }
}
